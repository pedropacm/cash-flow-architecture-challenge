# Consolidation service

The service owns daily balances, consolidation progress, and divergence records. It closes and reads ended financial days through the Entries M2M API, validates the incoming signed decimal movements, and persists the balance before advancing to the next date. Credits are positive, debits are negative, and the ending balance is the previous balance plus both signed totals.

## Configuration

Set `FINANCIAL_START_DATE` explicitly in `.env` before the first run. Use the earliest date to include, in ISO format. For an upgrade with entries already stored, choose a date on or before the earliest financial entry. Entries refuses startup if the configured date would omit an existing entry. Both databases pin their initial date and `FINANCIAL_ZONE` and reject subsequent configuration changes. Compose supplies the same values to both services, and the M2M caller sends them in `X-Financial-Calendar` so Entries rejects a mismatch before closure or read.

Set `ENTRIES_SERVICE_PASSWORD` privately for the Consolidation service and supply its BCrypt hash as `ENTRIES_SERVICE_PASSWORD_HASH` to Entries. Use the existing Entries key pair. Consolidation receives only the public key and validates user JWTs locally. Use HTTPS and restrict internal routes at the deployment boundary outside local development.

Use one scheduler instance. It checks at startup, at local midnight, and 60 seconds after each periodic run returns. The HTTP connection timeout defaults to 500 ms, and each consolidation request has a 5 s timeout. A transient failure permits two additional attempts, after 5 s and 15 s respectively. Once exhausted, the date remains pending and the next recovery run can start from it. These values can be set through the corresponding `CONSOLIDATION_*` application properties when running the service directly.

## Reports

- `GET /api/v1/financial-balance/report/d1` returns the previous local financial day's stored balance or HTTP 404 if it is unavailable.
- `GET /api/v1/financial-balance/report/period?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD` returns verified balances in date order over an inclusive period. An empty result returns HTTP 204.
- Both endpoints require a user JWT with profile `CONTADOR` or `GESTOR`. They read the Consolidation database even if Entries or user authentication is unavailable. Each balance exposes `date`, `previousBalance`, `balance`, `credits`, and `debits`.
- OpenAPI is available at `/v3/api-docs`, and Swagger UI at `/swagger-ui.html`.

## Divergence handling

If an existing balance disagrees with a calculated balance, the service commits a `consolidation_divergence` record with the expected and actual values. The original balance remains unchanged. The scheduler stops progressing after a divergence, including after restart. Reports exclude dates at or after the first divergence. Investigate the stored evidence and source entries before planning a repair. This increment provides no automatic repair or operator override.

## Verify

```sh
(cd backend && ./mvnw -B -ntp verify)
```

The reactor tests use disposable PostgreSQL containers. The Consolidation integration tests run its real HTTP client against a controlled Entries endpoint and cover chronological recovery, retries, idempotence, immutable balances, persistent divergence, and local JWT authorization.

The final local Maven run passed 15 unit tests and 18 PostgreSQL integration tests across both services. Load thresholds and remote GitHub Actions execution were outside this validation.

A disposable Compose run verified automatic consolidation at startup with the real Entries M2M endpoints. A credit of 10.12345 and a debit of -2.001 produced a balance of 8.12245. The same authenticated D-1 report remained available after Entries was stopped. The temporary containers, network, credentials, and database volume were removed.
