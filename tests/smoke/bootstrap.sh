#!/usr/bin/env bash
set -euo pipefail

retry_http() {
    curl --fail --silent --show-error --retry 25 --retry-delay 2 \
        --retry-all-errors --max-time 5 "$1"
}

check_health() {
    retry_http "http://127.0.0.1:$1/actuator/health" | jq -e '.status == "UP"' >/dev/null
}

check_health "${ENTRIES_PORT:-8081}"
check_health "${CONSOLIDATION_PORT:-8082}"
retry_http "http://127.0.0.1:${FRONTEND_PORT:-8080}/" | grep -F '<app-root>' >/dev/null

docker compose exec -T postgres bash -eu <<'POSTGRES'
export PGPASSWORD="$ENTRIES_DB_PASSWORD"
psql -h 127.0.0.1 -U entries -d entries -v ON_ERROR_STOP=1 -Atc 'SELECT 1'
if psql -h 127.0.0.1 -U entries -d consolidation -w -c 'SELECT 1' >/dev/null 2>&1; then
    echo 'Entries can access the consolidation database' >&2
    exit 1
fi

export PGPASSWORD="$CONSOLIDATION_DB_PASSWORD"
psql -h 127.0.0.1 -U consolidation -d consolidation -v ON_ERROR_STOP=1 -Atc 'SELECT 1'
if psql -h 127.0.0.1 -U consolidation -d entries -w -c 'SELECT 1' >/dev/null 2>&1; then
    echo 'Consolidation can access the entries database' >&2
    exit 1
fi
POSTGRES

docker compose run --rm k6 version | grep -E '^k6 v2\.4\.0([[:space:]]|$)'
echo 'Bootstrap smoke test passed'
