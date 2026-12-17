"""Validate Trivy inventories and enforce the dependency policy without modifying reports."""

import argparse
from collections import Counter
from datetime import datetime, timedelta, timezone
import json
from pathlib import Path
import re
import sys

SOURCES = {"entries": "jar", "consolidation": "jar", "npm": "npm"}
BLOCKING = {"HIGH", "CRITICAL"}
SEVERITIES = BLOCKING | {"UNKNOWN", "LOW", "MEDIUM"}
POLICY_FILE = Path(__file__).resolve().parents[1] / "infrastructure/security/adr-015.json"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read_json(path):
    return json.loads(path.read_text())


def maven_coordinates(component):
    return component["group"] + ":" + component["name"], component["version"]


def npm_lock_entries(inputs):
    lock = read_json(inputs / "npm/package-lock.json")
    require(lock["lockfileVersion"] == 3, "npm: unsupported lockfile schema")
    entries = [
        (item.get("name", path.rsplit("node_modules/", 1)[-1]), item["version"], item.get("dev") is True)
        for path, item in lock["packages"].items() if path
    ]
    require(entries, "npm: empty lockfile inventory")
    return entries


def expected_packages(source, inputs):
    if source == "npm":
        return {(name, version) for name, version, _ in npm_lock_entries(inputs)}

    bom = read_json(inputs / f"{source}.cdx.json")
    root = bom["metadata"]["component"]
    require(root["name"] == source and bom["components"], f"{source}: empty or mismatched SBOM")
    return {maven_coordinates(item) for item in [root, *bom["components"]]}


def scan_observations(source, inputs):
    report = read_json(inputs / f"{source}.json")
    require(report["SchemaVersion"] == 2, f"{source}: unsupported Trivy report schema")
    results = report["Results"]
    require(isinstance(results, list) and results, f"{source}: missing Trivy results")
    package_versions = {}
    reported = set()
    findings = set()
    severity_counts = Counter()

    for result in results:
        require(result["Type"] == SOURCES[source], f"{source}: unexpected inventory ecosystem")
        packages = result["Packages"]
        require(isinstance(packages, list) and packages, f"{source}: missing scanned packages")
        catalog = {(item["Name"], item["Version"]) for item in packages}
        reported.update(catalog)
        for name, version in catalog:
            package_versions.setdefault(name, set()).add(version)
        vulnerabilities = result.get("Vulnerabilities", [])
        require(isinstance(vulnerabilities, list), f"{source}: invalid vulnerabilities list")
        for item in vulnerabilities:
            pkg, version = item["PkgName"], item["InstalledVersion"]
            severity, identifier = item["Severity"], item["VulnerabilityID"]
            require((pkg, version) in catalog and severity in SEVERITIES and identifier,
                    f"{source}: invalid finding or finding absent from the scanned inventory")
            severity_counts[severity] += 1
            if severity in BLOCKING:
                findings.add((source, pkg, version, severity, identifier))

    expected = expected_packages(source, inputs)
    missing = expected - reported
    extra = reported - expected
    require(not missing and not extra,
            f"{source}: incomplete or mismatched inventory ({len(missing)} missing, {len(extra)} unexpected)")
    return package_versions, findings, severity_counts


def load_policy(path, inventories, npm_entries, now):
    policy = read_json(path)
    require(policy["decision"] == "ADR-015" and policy["scope"] == "local-demo"
            and isinstance(policy["owner"], str) and policy["owner"].strip(),
            "Invalid acceptance decision, scope, or owner")
    approved = datetime.fromisoformat(policy["approvedAt"])
    expires = datetime.fromisoformat(policy["expiresAt"])
    require(approved.utcoffset() == timedelta(0) and expires.utcoffset() == timedelta(0)
            and expires - approved == timedelta(days=30), "Invalid UTC acceptance window")
    require(approved <= now < expires, "ADR-015 is expired or not yet effective")

    allowed = set()
    require(isinstance(policy["exceptions"], list) and policy["exceptions"], "Empty acceptance policy")
    for group in policy["exceptions"]:
        pkg, version, severity = group["package"], group["version"], group["severity"]
        require(re.fullmatch(r"[@A-Za-z0-9_./:-]+", pkg) and re.fullmatch(r"\d+\.\d+\.\d+", version)
                and severity in BLOCKING, "Exceptions require an exact package, version, and severity")
        sources = group["sources"]
        ids = group["vulnerabilities"]
        require(isinstance(sources, list) and sources and len(set(sources)) == len(sources)
                and isinstance(ids, list) and ids, "Invalid acceptance sources or CVE list")
        for source in sources:
            require(SOURCES.get(source) == group["ecosystem"], f"{pkg}: invalid acceptance source")
            require(inventories[source].get(pkg) == {version},
                    f"{source}: ADR-015 requires exactly {pkg}@{version}, but its inventory differs")
            if source == "npm":
                require({dev for name, ver, dev in npm_entries if (name, ver) == (pkg, version)} == {True},
                        f"npm: ADR-015 requires {pkg}@{version} to remain development-only")
            for identifier in ids:
                require(re.fullmatch(r"CVE-\d{4}-\d{4,}", identifier), "Exceptions require exact CVE IDs")
                key = (source, pkg, version, severity, identifier)
                require(key not in allowed, f"Duplicate exception: {key}")
                allowed.add(key)
    return allowed, policy["expiresAt"]


def evaluate(inputs, scope, now, policy_file=POLICY_FILE):
    require(scope in ("strict", "local-demo"), "Unsupported gate scope")
    observations = {source: scan_observations(source, inputs) for source in SOURCES}
    findings = set().union(*(item[1] for item in observations.values()))
    totals = sum((item[2] for item in observations.values()), Counter())
    allowed, expires = (set(), None)
    if scope == "local-demo":
        allowed, expires = load_policy(policy_file, {key: value[0] for key, value in observations.items()},
                                       npm_lock_entries(inputs), now)

    def records(keys):
        fields = ("source", "package", "version", "severity", "id")
        return [dict(zip(fields, key)) for key in sorted(keys)]

    accepted, blocked = findings & allowed, findings - allowed
    return {
        "scope": scope, "status": "blocked" if blocked else "passed",
        "decision": "ADR-015" if scope == "local-demo" else None, "expiresAt": expires,
        "reportSeverityCounts": dict(totals),
        "acceptedUnique": len({key[1:] for key in accepted}),
        "blockedUnique": len({key[1:] for key in blocked}),
        "accepted": records(accepted), "blocked": records(blocked),
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--scope", choices=("strict", "local-demo"), required=True)
    parser.add_argument("inputs", type=Path)
    args = parser.parse_args()
    try:
        result = evaluate(args.inputs, args.scope, datetime.now(timezone.utc))
    except (OSError, KeyError, TypeError, ValueError) as error:
        print(json.dumps({"scope": args.scope, "status": "blocked", "error": str(error)}, indent=2))
        return 1
    print(json.dumps(result, indent=2))
    return int(result["status"] != "passed")


if __name__ == "__main__":
    sys.exit(main())
