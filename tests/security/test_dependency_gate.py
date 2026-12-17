from datetime import datetime, timezone
from importlib.util import module_from_spec, spec_from_file_location
import json
from pathlib import Path
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[2] / "scripts/dependency-gate.py"
SPEC = spec_from_file_location("dependency_gate", SCRIPT)
GATE = module_from_spec(SPEC)
SPEC.loader.exec_module(GATE)

DURING_ACCEPTANCE = datetime(2026, 12, 20, tzinfo=timezone.utc)
SPRING = "org.springframework:spring-webmvc"
POLICY = json.loads(GATE.POLICY_FILE.read_text())


def package(name, version):
    return {"Name": name, "Version": version}


def vulnerability(name, version, cve, severity):
    return {"PkgName": name, "InstalledVersion": version, "VulnerabilityID": cve, "Severity": severity}


class DependencyGateTest(unittest.TestCase):
    def setUp(self):
        scratch = tempfile.TemporaryDirectory()
        self.addCleanup(scratch.cleanup)
        self.path = Path(scratch.name)
        (self.path / "npm").mkdir()
        self.write("npm/package-lock.json", {
            "lockfileVersion": 3, "packages": {
                "": {"name": "test"},
                "node_modules/tar": {"version": "7.5.24", "dev": True},
                "node_modules/other": {"version": "1.0.0"},
            },
        })
        for source in ("entries", "consolidation"):
            root = {"group": "com.cashflow", "name": source, "version": "0.1.0"}
            self.write(f"{source}.cdx.json", {
                "metadata": {"component": root},
                "components": [{"group": "org.springframework", "name": "spring-webmvc", "version": "6.2.19"}],
            })
            self.write_report(source, [package(SPRING, "6.2.19"), package(f"com.cashflow:{source}", "0.1.0")],
                              [vulnerability(SPRING, "6.2.19", cve, "CRITICAL")
                               for cve in POLICY["exceptions"][0]["vulnerabilities"]])
        self.write_report("npm", [package("tar", "7.5.24"), package("other", "1.0.0")],
                          [vulnerability("tar", "7.5.24", cve, "HIGH")
                           for cve in POLICY["exceptions"][1]["vulnerabilities"]])

    def write(self, name, data):
        (self.path / name).write_text(json.dumps(data))

    def write_report(self, source, packages, vulnerabilities):
        self.write(f"{source}.json", {"SchemaVersion": 2, "Results": [{
            "Type": GATE.SOURCES[source], "Packages": packages, "Vulnerabilities": vulnerabilities,
        }]})

    def read(self, name):
        return json.loads((self.path / name).read_text())

    def evaluate(self, scope="local-demo", now=DURING_ACCEPTANCE):
        return GATE.evaluate(self.path, scope, now)

    def test_only_demo_accepts_the_23_distinct_findings_and_leaves_reports_unchanged(self):
        saved = {name: (self.path / name).read_bytes() for name in ("npm.json", "entries.json", "consolidation.json")}
        demo = self.evaluate()
        self.assertEqual(demo["status"], "passed")
        self.assertEqual(demo["acceptedUnique"], 23)
        self.assertEqual(demo["reportSeverityCounts"], {"CRITICAL": 4, "HIGH": 21})
        strict = self.evaluate("strict")
        self.assertEqual((strict["status"], strict["blockedUnique"]), ("blocked", 23))
        self.assertEqual(saved, {name: (self.path / name).read_bytes() for name in saved})

    def test_new_high_finding_in_the_accepted_package_remains_blocking(self):
        report = self.read("npm.json")
        report["Results"][0]["Vulnerabilities"].append(vulnerability("tar", "7.5.24", "CVE-2026-99999", "HIGH"))
        self.write("npm.json", report)
        self.assertEqual(self.evaluate()["blockedUnique"], 1)

    def test_severity_change_is_not_covered(self):
        report = self.read("npm.json")
        report["Results"][0]["Vulnerabilities"][0]["Severity"] = "CRITICAL"
        self.write("npm.json", report)
        self.assertEqual(self.evaluate()["blockedUnique"], 1)

    def test_scope_change_to_npm_runtime_is_blocking(self):
        lock = self.read("npm/package-lock.json")
        lock["packages"]["node_modules/tar"]["dev"] = False
        self.write("npm/package-lock.json", lock)
        with self.assertRaisesRegex(ValueError, "development-only"):
            self.evaluate()

    def test_different_package_with_the_same_advisory_is_blocking(self):
        report = self.read("npm.json")
        cve = POLICY["exceptions"][1]["vulnerabilities"][0]
        report["Results"][0]["Vulnerabilities"].append(vulnerability("other", "1.0.0", cve, "HIGH"))
        self.write("npm.json", report)
        self.assertEqual(self.evaluate()["blockedUnique"], 1)

    def test_expired_or_not_yet_effective_policy_fails(self):
        for timestamp in (POLICY["expiresAt"], "2026-12-16T01:05:00Z"):
            with self.subTest(timestamp=timestamp), self.assertRaisesRegex(ValueError, "expired or not yet effective"):
                self.evaluate(now=datetime.fromisoformat(timestamp))

    def test_version_drift_fails_even_when_the_finding_disappears(self):
        lock = self.read("npm/package-lock.json")
        lock["packages"]["node_modules/tar"]["version"] = "8.0.2"
        self.write("npm/package-lock.json", lock)
        self.write_report("npm", [package("tar", "8.0.2"), package("other", "1.0.0")], [])
        with self.assertRaisesRegex(ValueError, "requires exactly tar@7.5.24"):
            self.evaluate()

    def test_partial_nonempty_inventory_fails(self):
        self.write_report("npm", [package("tar", "7.5.24")], [])
        with self.assertRaisesRegex(ValueError, "incomplete or mismatched"):
            self.evaluate()

    def test_partial_java_inventory_fails_even_when_the_root_package_is_present(self):
        self.write_report("entries", [package("com.cashflow:entries", "0.1.0")], [])
        with self.assertRaisesRegex(ValueError, "entries: incomplete or mismatched"):
            self.evaluate()

    def test_missing_report_fails(self):
        (self.path / "entries.json").unlink()
        with self.assertRaises(FileNotFoundError):
            self.evaluate()
