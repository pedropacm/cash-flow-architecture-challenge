#!/usr/bin/env bash
set -euo pipefail

for variable in DEMO_EMPLOYEE_PASSWORD DEMO_ACCOUNTANT_PASSWORD DEMO_MANAGER_PASSWORD; do
    if [[ -z "${!variable:-}" ]]; then
        read -rsp "Enter $variable: " "$variable"
        printf '\n' >&2
    fi
    export "$variable"
done

# Only generated BCrypt hashes are sent to PostgreSQL. Existing logins are preserved.
python3 - <<'PYTHON' | docker compose exec -T postgres sh -eu -c '
    export PGPASSWORD="$ENTRIES_DB_PASSWORD"
    exec psql -h 127.0.0.1 -U entries -d entries -v ON_ERROR_STOP=1
'
import os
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
print("COMMIT;")
PYTHON
