#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
root=$PWD
evidence=${1:?Usage: tests/quality/run-compose.sh /path/to/new-evidence-directory}
mkdir -- "$evidence"
evidence=$(realpath "$evidence")
workspace=$(mktemp -d /tmp/cashflow-quality.XXXXXXXX)
export DEMO_COMPOSE_PROJECT="cashflow-m9-$(openssl rand -hex 6)"
export QUALITY_SCHEDULER_ENABLED=false
initialized=false

cleanup() {
    result=$?
    if [[ "$initialized" == true ]]; then
        if (( result != 0 )); then "${compose[@]}" logs --tail=60 > "$evidence/compose.log"; fi
        # This project was generated for this run, and setup rejected any preexisting volume.
        "${compose[@]}" down --volumes
    fi
    cd "$root"
    python3 -c 'import shutil, sys; shutil.rmtree(sys.argv[1])' "$workspace"
}
trap cleanup EXIT

# Copy project sources without ignored files, local secrets, or Git metadata.
git ls-files -co --exclude-standard -z | tar -cf - --null -T - | tar -xpf - -C "$workspace"
cd "$workspace"
bash scripts/setup-local.sh --demo
compose=(docker compose --env-file .env.demo -p "$DEMO_COMPOSE_PROJECT" -f compose.yaml -f tests/quality/compose.yaml)
initialized=true

{
    date --iso-8601=seconds
    uname -srmo
    lscpu | awk '/^Architecture:|^CPU\(s\):|^Model name:/'
    docker version --format 'Docker {{.Server.Version}}'
    docker compose version
    docker info --format 'Docker engine: {{.OperatingSystem}}, {{.NCPU}} CPUs, {{.MemTotal}} bytes memory'
    grep -o 'image: postgres:[^ ]*' compose.yaml
} > "$evidence/environment.txt"

"${compose[@]}" up --build --detach
proxy="http://$("${compose[@]}" port frontend 80)"
management="http://$("${compose[@]}" port consolidation 8080)"
entries="http://$("${compose[@]}" port entries 8080)"
for service in "$management" "$entries"; do
    curl -fsS --retry 25 --retry-delay 2 --retry-all-errors --max-time 5 "$service/actuator/health" |
        jq -e '.status == "UP"' >/dev/null
done
bash scripts/provision-demo-users.sh --demo
probe() { python3 tests/quality/probe.py "$1" "$proxy" "$management" "$evidence"; }

probe pending
"${compose[@]}" stop consolidation
"${compose[@]}" ps --all --format json > "$evidence/outage-services.json"
probe outage

export QUALITY_SCHEDULER_ENABLED=true
"${compose[@]}" up --detach consolidation
management="http://$("${compose[@]}" port consolidation 8080)"
for attempt in {1..30}; do
    status=$(curl -s --max-time 2 --output /dev/null --write-out '%{http_code}'         --header @<(printf 'Authorization: Bearer %s\n' "$(cat .quality-token)")         "$proxy/api/v1/financial-balance/report/d1" || true)
    if [[ "$status" == 200 ]]; then break; fi
    sleep 1
done
probe recovered

version=$("${compose[@]}" run --rm -T k6 version)
printf '%s\n' "$version" >> "$evidence/environment.txt"
[[ "$version" == k6\ v2.4.0* ]]
"${compose[@]}" images > "$evidence/images.txt"
probe before
k6_result=0
"${compose[@]}" run --rm -T --user "$(id -u):$(id -g)"     --volume "$workspace/.quality-token:/run/quality/token:ro"     --volume "$workspace/tests/quality/report-d1.js:/work/report-d1.js:ro"     --volume "$evidence:/evidence"     --env "EXPECTED_ID=$(jq -er '.id' "$evidence/recovery.json")"     --env "EXPECTED_DATE=$(jq -er '.date' "$evidence/recovery.json")"     k6 run --quiet /work/report-d1.js > "$evidence/k6.log" 2>&1 || k6_result=$?
probe after
jq -e '.completeAccounting and .scheduled == 3000 and .successful >= 2850' "$evidence/k6-report.json" >/dev/null
test "$k6_result" -eq 0
printf 'Evidence saved in %s\n' "$evidence"
