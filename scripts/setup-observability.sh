#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "${BASH_SOURCE[0]}")/.."

python3 - <<'PYTHON'
import bcrypt
import os
import secrets
from pathlib import Path

paths = [Path(".env.observability"), Path("secrets/observability/prometheus-password"),
         Path("secrets/observability/grafana-password")]
existing = [path.exists() or path.is_symlink() for path in paths]
if all(existing):
    print("Monitoring credentials already exist and were preserved.")
elif any(existing):
    raise SystemExit("Monitoring configuration is incomplete. Restore the existing files before retrying.")
else:
    paths[1].parent.mkdir(parents=True, exist_ok=True)
    password = secrets.token_hex(24)
    password_hash = bcrypt.hashpw(password.encode(), bcrypt.gensalt(rounds=10)).decode()
    paths[1].open("x").write(password)
    paths[2].open("x").write(secrets.token_hex(24))
    paths[0].open("x").write(
        "MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,prometheus\n"
        "OBSERVABILITY_HISTOGRAM_ENABLED=true\n"
        f"OBSERVABILITY_SCRAPE_PASSWORD_HASH='{password_hash}'\n"
        f"OBSERVABILITY_USER={os.getuid()}:{os.getgid()}\n"
    )
    print("Generated private credentials for Prometheus and Grafana.")
PYTHON
