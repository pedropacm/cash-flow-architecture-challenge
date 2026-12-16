#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

mode=${1:-}
if [[ $# -gt 1 || ( -n "$mode" && "$mode" != --demo ) ]]; then
    printf 'Usage: %s [--demo]\n' "$0" >&2
    exit 2
fi
env_file=.env
compose=(docker compose)
if [[ "$mode" == --demo ]]; then
    env_file=.env.demo
    [[ -f "$env_file" ]] || { printf 'Run scripts/setup-local.sh --demo first.\n' >&2; exit 1; }
    compose+=(--env-file "$env_file" --project-name "${DEMO_COMPOSE_PROJECT:-cashflow-demo}")
fi

for variable in DEMO_EMPLOYEE_PASSWORD DEMO_ACCOUNTANT_PASSWORD DEMO_MANAGER_PASSWORD; do
    if [[ -z "${!variable:-}" ]]; then
        if [[ -f "$env_file" ]]; then
            value=$(sed -n "s/^$variable=\([a-f0-9]\{48\}\)$/\1/p" "$env_file")
            if [[ "$value" =~ ^[a-f0-9]{48}$ ]]; then
                printf -v "$variable" '%s' "$value"
            fi
        fi
        if [[ -z "${!variable:-}" ]]; then
            read -rsp "Enter $variable: " "$variable"
            printf '\n' >&2
        fi
    fi
    export "$variable"
done

# Only generated BCrypt hashes are sent to PostgreSQL. Existing logins are preserved.
python3 - "$mode" <<'PYTHON' | "${compose[@]}" exec -T postgres sh -eu -c '
    export PGPASSWORD="$ENTRIES_DB_PASSWORD"
    exec psql -h 127.0.0.1 -U entries -d entries -v ON_ERROR_STOP=1
'
import os
import sys
import bcrypt

accounts = [
    ("funcionario", "Funcionária de demonstração", "EMPLOYEE", "DEMO_EMPLOYEE_PASSWORD"),
    ("contador", "Contador de demonstração", "ACCOUNTANT", "DEMO_ACCOUNTANT_PASSWORD"),
    ("gestor", "Gestora de demonstração", "MANAGER", "DEMO_MANAGER_PASSWORD"),
]
passwords = [os.environ[account[3]].encode() for account in accounts]
if len(set(passwords)) != len(accounts) or any(not 12 <= len(password) <= 72 for password in passwords):
    raise SystemExit("Use distinct passwords with 12 to 72 UTF-8 bytes.")

print("BEGIN;")
for (login, name, role, _), password in zip(accounts, passwords):
    password_hash = bcrypt.hashpw(password, bcrypt.gensalt(rounds=12)).decode()
    print(f"""
        INSERT INTO user_account (id, name, email, login, password_hash, role)
        VALUES (gen_random_uuid(), '{name}', '{login}@example.test', '{login}', '{password_hash}', '{role}')
        ON CONFLICT (login) DO NOTHING;
    """)
if sys.argv[1] == "--demo":
    # The isolated demo uses the configured first day, with genuine closure by the scheduler.
    print("""
        DO $demo$
        DECLARE
            seed_date date;
            seed_zone text;
            author uuid;
            day_status text;
        BEGIN
            SELECT start_date, zone INTO STRICT seed_date, seed_zone FROM financial_calendar WHERE singleton;
            IF seed_date >= (CURRENT_TIMESTAMP AT TIME ZONE seed_zone)::date THEN
                RAISE EXCEPTION 'The demo requires an ended first financial day';
            END IF;
            SELECT id INTO STRICT author FROM user_account WHERE login = 'contador';
            INSERT INTO financial_day (date) VALUES (seed_date) ON CONFLICT (date) DO NOTHING;
            SELECT status INTO STRICT day_status FROM financial_day WHERE date = seed_date FOR UPDATE;
            IF day_status = 'OPEN' THEN
                INSERT INTO financial_entry (id, user_id, date, creation_date, value, nature, description, idempotency_key)
                VALUES (gen_random_uuid(), author, seed_date, seed_date::timestamp AT TIME ZONE seed_zone,
                            125.50, 'CREDIT', 'Recebimento de venda', 'demo-opening-credit'),
                       (gen_random_uuid(), author, seed_date, seed_date::timestamp AT TIME ZONE seed_zone,
                            -25.25, 'DEBIT', 'Compra de insumos', 'demo-opening-debit')
                ON CONFLICT (user_id, idempotency_key) DO NOTHING;
            END IF;
            IF (SELECT count(*) FROM financial_entry WHERE date = seed_date AND user_id = author
                AND idempotency_key IN ('demo-opening-credit', 'demo-opening-debit')) <> 2 THEN
                RAISE EXCEPTION 'Demo history is missing. Provision it before starting Consolidation';
            END IF;
        END
        $demo$;
    """)
print("COMMIT;")
PYTHON
