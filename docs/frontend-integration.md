# Frontend and integration

The Angular workspace provides sign-in, sign-out, credit and debit entries, and daily and period reports. Employees can create entries, accountants can create entries and view reports, and managers can view reports. The browser retains the JWT only in memory. Role checks on the server remain authoritative.

Amounts are kept as decimal text in the UI. The frontend sends exact JSON number tokens with `lossless-json` and reads monetary tokens from the raw response before formatting them. An entry that has not been acknowledged keeps its idempotency key for a retry with the same user and payload, within the current page lifetime. Reloading the page discards session and retry state.

Nginx serves the application and explicitly proxies only the public login, entry, and report routes on the same origin. Internal M2M routes are unavailable through the frontend. A failed Entries upstream does not prevent Nginx from serving assets or forwarding authenticated report requests to Consolidation.

See the [Quick start](../README.md#quick-start) for setup and provisioning, and [Tests](../README.md#tests) for verification commands.

## Validation record

The Angular production build and all five unit tests passed. A disposable Compose run provisioned all three accounts, preserved them on a second run, and passed the authenticated smoke test through Nginx. The D-1 report remained accessible after Entries was stopped. The temporary environment was removed. The remote GitHub Actions run and an interactive browser review were outside the completed validation.
