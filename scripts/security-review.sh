#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "${BASH_SOURCE[0]}")/.."

mode=${1:?Usage: scripts/security-review.sh secrets|dependencies [output-directory]}
destination=${2:-test-results/security}
mkdir -p "$destination"
destination=$(realpath "$destination")
workspace=$(mktemp -d /tmp/cashflow-security.XXXXXXXX)
trap 'python3 -c "import shutil,sys; shutil.rmtree(sys.argv[1])" "$workspace"' EXIT
identity="$(id -u):$(id -g)"

case "$mode" in
    secrets)
        mkdir "$workspace/source" "$workspace/history"
        git ls-files -co --exclude-standard -z | tar -cf - --null -T - | tar -xpf - -C "$workspace/source"
        # Scan a separate clone so the history scanner never sees ignored local files.
        git clone --quiet --mirror --no-hardlinks . "$workspace/history/repository.git"
        result=0
        for scope in dir git; do
            code=0
            args=(/scan/source)
            if [[ "$scope" == git ]]; then args=(--log-opts=--all /scan/history/repository.git); fi
            docker run --rm --user "$identity" --volume "$workspace:/scan" \
                ghcr.io/gitleaks/gitleaks:v8.24.3 "$scope" "${args[@]}" --no-banner --redact=100 \
                --report-format json --report-path "/scan/$scope.json" --exit-code 3 || code=$?
            if [[ -f "$workspace/$scope.json" ]]; then
                # Select evidence fields explicitly, leaving out secret material and commit messages.
                jq '[.[] | {RuleID, File, StartLine, EndLine, Commit}]' "$workspace/$scope.json" \
                    > "$destination/gitleaks-$scope.json"
            fi
            if (( code != 0 )); then result=$code; fi
        done
        exit "$result"
        ;;
    dependencies)
        # Inventory Maven's resolved runtime graph, without downloading a separate JAR index.
        backend/build-with-wrapper.sh -pl entries,consolidation \
            org.cyclonedx:cyclonedx-maven-plugin:2.9.3:makeBom \
            -DoutputFormat=json -DincludeTestScope=false -DincludeProvidedScope=false \
            -DincludeSystemScope=false -Dcyclonedx.skipAttach=true
        mkdir "$workspace/npm"
        cp -- frontend/package-lock.json "$workspace/npm/"
        cp -- backend/entries/target/bom.json "$workspace/entries.cdx.json"
        cp -- backend/consolidation/target/bom.json "$workspace/consolidation.cdx.json"
        cache=${TRIVY_CACHE_DIR:-${XDG_CACHE_HOME:-$HOME/.cache}/cashflow-trivy}
        mkdir -p "$cache"
        trivy=(docker run --rm --user "$identity" --volume "$workspace:/scan" --volume "$(realpath "$cache"):/cache"
            aquasec/trivy:0.68.2 --cache-dir /cache)
        common=(--timeout 6m --no-progress --scanners vuln --pkg-types library --list-all-pkgs --format json)
        scan_failed=0
        "${trivy[@]}" filesystem "${common[@]}" --include-dev-deps --output /scan/npm.json /scan/npm || scan_failed=1
        if [[ -f "$workspace/npm.json" ]]; then
            cp -- "$workspace/npm.json" "$destination/dependency-npm.json"
        fi
        for service in entries consolidation; do
            cp -- "$workspace/$service.cdx.json" "$destination/$service.cdx.json"
            "${trivy[@]}" sbom "${common[@]}" --output "/scan/$service.json" "/scan/$service.cdx.json" || scan_failed=1
            if [[ -f "$workspace/$service.json" ]]; then
                cp -- "$workspace/$service.json" "$destination/dependency-$service.json"
            fi
        done
        test "$scan_failed" -eq 0
        jq -e 'any(.Results[]?; .Type == "npm" and (.Packages | length) > 0)' "$workspace/npm.json" >/dev/null
        for service in entries consolidation; do
            jq -e 'any(.Results[]?; (.Packages | length) > 0)' "$workspace/$service.json" >/dev/null || {
                printf 'No Java inventory was scanned for %s.\n' "$service" >&2
                exit 1
            }
        done
        jq -s '[.[].Results[]?.Vulnerabilities[]?] |
             group_by(.Severity) | map({severity: .[0].Severity, count: length})' \
            "$workspace/entries.json" "$workspace/consolidation.json" "$workspace/npm.json"
        jq -se 'all(.[].Results[]?.Vulnerabilities[]?; .Severity != "HIGH" and .Severity != "CRITICAL")' \
            "$workspace/entries.json" "$workspace/consolidation.json" "$workspace/npm.json" >/dev/null
    ;;
    *)
        printf 'Unknown security review mode: %s\n' "$mode" >&2
        exit 2
        ;;
esac
