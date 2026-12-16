# Frontend and integration

The Angular workspace provides sign-in, sign-out, credit and debit entries, and daily and period reports. Employees can create entries, accountants can create entries and view reports, and managers can view reports. The browser retains the JWT only in memory. Role checks on the server remain authoritative.

Amounts are kept as decimal text in the UI. The frontend sends exact JSON number tokens with `lossless-json` and reads monetary tokens from the raw response before formatting them. An entry that has not been acknowledged keeps its idempotency key for a retry with the same user and payload, within the current page lifetime. Reloading the page discards session and retry state.

Nginx serves the application and explicitly proxies only the public login, entry, and report routes on the same origin. Internal M2M routes are unavailable through the frontend. A failed Entries upstream does not prevent Nginx from serving assets or forwarding authenticated report requests to Consolidation.

## Run and provision demo accounts

Follow [Project Bootstrap](project-bootstrap.md) and [Consolidation](consolidation.md) to initialize the database passwords, M2M credentials, key pair, and financial calendar. Start the services, wait for Entries to be healthy, then run:

```sh
docker compose up --build --detach
bash scripts/provision-demo-users.sh
```

Open http://127.0.0.1:8080. Provisioning creates `funcionario`, `contador`, and `gestor` with Brazilian Portuguese display names. The script requires Python 3 with `bcrypt` and accepts distinct passwords of 12 to 72 UTF-8 bytes. Enter them when prompted or supply `DEMO_EMPLOYEE_PASSWORD`, `DEMO_ACCOUNTANT_PASSWORD`, and `DEMO_MANAGER_PASSWORD` privately in the environment. Only hashes go to the database, and rerunning the script preserves any existing logins. No demo credentials are shipped in the repository.

## Verify

```sh
npm --prefix frontend ci
npm --prefix frontend test
npm --prefix frontend run build
bash tests/smoke/bootstrap.sh
npm --prefix frontend run test:smoke
```

Run the integrated smoke test on a disposable Compose database with `FINANCIAL_START_DATE` set to the previous day in `FINANCIAL_ZONE`. Export that date and the three demo passwords to the smoke process. The test creates sample entries. Use `FRONTEND_ORIGIN` if the frontend port differs from the default.

The integrated smoke test exercises the Angular bundle delivery and the public APIs through Nginx. It checks authentication, profile permissions, precise credits and debits, idempotent replay, blocked M2M routes, and period coverage.

## Validation record

The Angular production build and all five unit tests passed. A disposable Compose run provisioned all three accounts, preserved them on a second run, and passed the authenticated smoke test through Nginx. The D-1 report remained accessible after Entries was stopped. The temporary environment was removed. The remote GitHub Actions run and an interactive browser review were outside the completed validation.
