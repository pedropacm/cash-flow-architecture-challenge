# Quality and performance

## Reproduce

Run from the repository root with the [Quick Start prerequisites](../README.md#quick-start). Use a new output directory for each run.

```sh
bash tests/quality/run-compose.sh /tmp/cashflow-quality-run
(cd backend && ./mvnw -B -ntp verify)
```

The [Compose runner](../tests/quality/run-compose.sh) copies the project into a temporary workspace, reuses the [demo setup](../scripts/setup-local.sh) and [provisioner](../scripts/provision-demo-users.sh), and assigns a unique Compose project and ephemeral loopback ports. It removes only the temporary project's resources and workspace. The evidence directory retains the run conditions, outage and recovery JSON, the k6 summary and log, and the two server timer readings. The JWT is mounted from a private file outside the evidence directory and removed with the workspace.

## Acceptance and measurement

- **NFR-001.** Start healthy services with the scheduler paused in the test environment so the historical day is pending. Stop only Consolidation. The [probe](../tests/quality/probe.py) checks that reporting is unavailable, signs in again through Nginx, creates a credit and debit, and reads both stored entries back by ID. Restart Consolidation with its normal scheduler enabled and check that it processes the pending day and that the two entries remain unchanged. These entries belong to the current day and are therefore outside D-1.
- **NFR-002 and NFR-003.** The [k6 scenario](../tests/quality/report-d1.js) uses a JWT obtained through the login API before load. It sends one D-1 request per iteration through Nginx with a two-second timeout and no redirects. The executor schedules 50 iterations per second for 60 seconds, with 110 preallocated VUs. A success requires HTTP 200 and the exact consolidated ID, date and signed totals of the demo fixture. HTTP errors, communication failures, timeouts, invalid content and dropped iterations are mutually exclusive loss categories. The run also checks that all 3,000 scheduled iterations are accounted for. The acceptance threshold is 2,850 successes.
- **Latency.** The k6 wall-clock metric covers the client call from start to return. The native HTTP duration covers send, wait and receive. Two snapshots of Micrometer's `http.server.requests` timer on Consolidation, filtered by D-1 and GET, yield the server count and mean for the load window. The server maximum is a rolling upper bound that also includes the preflight requests. This timer measures work inside Spring Boot and excludes the Nginx hop and time spent outside the server observation. It gives separate evidence for the 1.5-second processing budget. The [test-only Compose override](../tests/quality/compose.yaml) enables the timer endpoint; it remains unexposed by default and requires the manager role when enabled.
- **NFR-004.** Reuse the existing [Entries](../backend/entries/src/test/java/com/cashflow/entries/entry/FinancialEntriesIT.java) and [Consolidation](../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/ConsolidationIT.java) suites. They exercise row-level contention, timeout and retry, immutable records, chronological recovery, idempotent balances, and divergence that persists across runner restarts.

## Results

### NFR-001 — Passed

On 2026-12-16, only Consolidation was stopped. Entries, Nginx and PostgreSQL remained running. D-1 returned HTTP 502 through Nginx, while a new employee login returned HTTP 200. Entries returned HTTP 201 for a credit of 19.87501 and a debit of −7.12509. GET by ID returned HTTP 200 with the exact stored values during the outage and after recovery.

After restarting Consolidation with the scheduler enabled, D-1 for 2026-12-15 returned HTTP 200. The previous balance was 0, credits were 125.50, debits were −25.25, and the ending balance was 100.25. The historical day changed from pending to consolidated while today's two outage entries remained intact.

### NFR-004 — Passed in the existing PostgreSQL tests

Maven verified 15 unit tests and 19 integration tests. The Entries suite observed the closure waiting on a PostgreSQL lock while an admitted write remained uncommitted. A write for the next day completed during that wait. The admitted write appeared in the closed-day result, a retroactive write was rejected, and a replay returned the same record. A separate test held the exclusive lock long enough to trigger HTTP 503 and verified that retrying with the original key succeeded after rollback. Concurrent writes sharing one key persisted one row. The runtime role was denied update, delete and truncate operations on entries.

The Consolidation suite confirmed that a matching replay leaves the balance unchanged, an update is denied, and a discrepancy is persisted and prevents later processing after restart. These are deterministic integrity and contention checks. The read benchmark does not characterize sustained write throughput or the distribution of waits during a loaded closing operation.

### NFR-002 and NFR-003 — Load results

**Both passed.** On 2026-12-16, around 20:34–20:35 BRT, k6 2.4.0 completed the scheduled run through Nginx in 60.001 seconds.

| Measure | Result |
|---|---:|
| Scheduled / attempted | 3,000 / 3,000 |
| Confirmed successes | 3,000 (100%) |
| Losses | 0 (0%) |
| HTTP / communication / timeout / content failures | 0 / 0 / 0 / 0 |
| Dropped iterations | 0 |
| Effective throughput over the scheduled window | 50 successful requests/s |
| Acceptance | 3,000 successes ≥ 2,850 required |

| Latency (ms) | p50 | p95 | p99 | Maximum |
|---|---:|---:|---:|---:|
| k6 client wall clock | 4.00 | 7.00 | 9.00 | 29.00 |
| k6 HTTP duration | 3.73 | 6.93 | 8.63 | 27.07 |

The internal Spring HTTP timer increased from 3 to 3,003 observations and accumulated 7.8311 seconds across the 3,000 additional observations, for **2.61 ms mean server processing time**. Its rolling maximum was already 96.81 ms before the run and remained 96.81 ms after it. That is an upper bound for the measured load window and falls below the 1,500 ms processing budget. The 29 ms client maximum uses a different measurement window and scope. No hard server deadline or production capacity is inferred from the observed times.

**Environment.** Docker Desktop 29.10.1 with Compose 5.8.1 on Linux x86-64 under WSL2, kernel 6.18.58.1. The engine had 10 logical CPUs on an Intel Core i5-13450HX and 8,329,064,448 bytes of memory. The generator and services shared the engine and the private Compose bridge. PostgreSQL 17.7 and individually deployed application containers ran with the Compose defaults. Load targeted one verified, persisted D-1 fixture over HTTP, with no concurrent workload generated by the test. Login and the integrity test suite finished before the load window.

The first setup attempt stopped before load because the snapshot copy made the mounted SQL unreadable to PostgreSQL. The runner now preserves the source file modes when extracting its temporary workspace. The completed run used the same acceptance criteria. The repository preserves the [k6 summary](evidence/m9/k6-report.json), [environment](evidence/m9/environment.txt), [server timer before](evidence/m9/server-before.json) and [after](evidence/m9/server-after.json), and the [outage state](evidence/m9/outage-services.json), [outage responses](evidence/m9/outage.json) and [recovery response](evidence/m9/recovery.json). Test record IDs and container details were removed from the outage and recovery evidence. JWTs and passwords were never included.

## Raw test evidence

The raw measurements collected during the M9 validation
are available in the [evidence directory](evidence/m9/).

These artifacts provide traceability and support the
reproduction and independent verification of the
documented results.