#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "${BASH_SOURCE[0]}")/.."

mode=${1:-}
if [[ $# -gt 1 || ( -n "$mode" && "$mode" != --demo ) ]]; then
    printf 'Usage: %s [--demo]\n' "$0" >&2
    exit 2
fi

env_file=.env
key_dir=secrets
compose=(docker compose)
if [[ "$mode" == --demo ]]; then
    env_file=.env.demo
    key_dir=secrets/demo
    compose+=(--project-name "${DEMO_COMPOSE_PROJECT:-cashflow-demo}")
fi

if [[ -e "$env_file" || -L "$env_file" ]]; then
    printf '%s already exists. Existing configuration, keys and data were left untouched.\n' "$env_file"
    exit 0
fi

python3 -c 'import bcrypt' >/dev/null
stage=$(mktemp -d .env.setup.XXXXXXXX)
trap 'rm -f -- "$stage/config" "$stage/private.pem" "$stage/public.pem"; rmdir -- "$stage"' EXIT
private_key="$key_dir/entries-jwt-private.pem"
public_key="$key_dir/entries-jwt-public.pem"

# Generate all credentials in a private staging directory before publishing the configuration.
python3 - "$mode" "$key_dir" > "$stage/config" <<'PYTHON'
import bcrypt
from datetime import datetime, timedelta
import os
import secrets
import sys
from zoneinfo import ZoneInfo

mode, key_dir = sys.argv[1:]
demo = mode == "--demo"
zone = "America/Sao_Paulo"
today = datetime.now(ZoneInfo(zone)).date()
for name in ("POSTGRES_PASSWORD", "ENTRIES_DB_PASSWORD", "ENTRIES_APP_DB_PASSWORD", "CONSOLIDATION_DB_PASSWORD",
             "DEMO_EMPLOYEE_PASSWORD", "DEMO_ACCOUNTANT_PASSWORD", "DEMO_MANAGER_PASSWORD"):
    print(f"{name}={secrets.token_hex(24)}")
service_password = secrets.token_hex(24)
service_hash = bcrypt.hashpw(service_password.encode(), bcrypt.gensalt(rounds=12)).decode()
print(f"ENTRIES_SERVICE_PASSWORD={service_password}")
print(f"ENTRIES_SERVICE_PASSWORD_HASH='{service_hash}'")
print(f"FINANCIAL_ZONE={zone}")
print(f"FINANCIAL_START_DATE={today - timedelta(days=1) if demo else today}")
print(f"ENTRIES_CONTAINER_USER={os.getuid()}:{os.getgid()}")
print(f"ENTRIES_JWT_PRIVATE_KEY_FILE=./{key_dir}/entries-jwt-private.pem")
print(f"ENTRIES_JWT_PUBLIC_KEY_FILE=./{key_dir}/entries-jwt-public.pem")
if demo:
    print(f"COMPOSE_PROJECT_NAME={os.environ.get('DEMO_COMPOSE_PROJECT', 'cashflow-demo')}")
    print("FRONTEND_PORT=18080")
    print("ENTRIES_PORT=18081")
    print("CONSOLIDATION_PORT=18082")
PYTHON

project=$("${compose[@]}" --env-file "$stage/config" config --format json | jq -er '.name')
volumes=$(docker volume ls --quiet --filter "label=com.docker.compose.project=$project")
if [[ -n "$volumes" ]]; then
    printf 'Project %s already has a Docker volume. Restore its original configuration before continuing.\n' "$project" >&2
    exit 1
fi

if [[ -e "$private_key" || -L "$private_key" || -e "$public_key" || -L "$public_key" ]]; then
    if [[ ! -f "$private_key" || ! -f "$public_key" ]] ||
            ! openssl pkey -in "$private_key" -passin pass: -pubout -out "$stage/private.pem" ||
            ! openssl pkey -pubin -in "$public_key" -pubout -out "$stage/public.pem" ||
            ! cmp -s "$stage/private.pem" "$stage/public.pem"; then
        printf 'Existing JWT keys are incomplete or do not match. Restore the original pair.\n' >&2
        exit 1
    fi
else
    mkdir -p "$key_dir"
    openssl genpkey -quiet -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$stage/private.pem"
    openssl pkey -in "$stage/private.pem" -pubout -out "$stage/public.pem"
    ln -- "$stage/private.pem" "$private_key"
    ln -- "$stage/public.pem" "$public_key"
fi
ln -- "$stage/config" "$env_file"
printf 'Created %s and prepared the local JWT key pair. No services or volumes were modified.\n' "$env_file"
