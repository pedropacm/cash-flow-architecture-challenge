# Architecture Assessment and Defense

## Final assessment

Implementation revision `7c9866ea24f7`, with Spring Boot 3.5.16 and Angular 21.2.27 after M10.1, passed the local validation scenarios for the Must functional requirements and NFR-001 through NFR-004. The [architecture baseline and C4 views](04-solution-strategy.md), [requirements](requirements/requirements.md), [traceability matrix](README.md#rastreabilidade-da-implementação) and [architecture governance](../architecture/README.md) define the review scope.

The [Quick Start](../README.md#quick-start) passed from a fresh local clone in an isolated Compose project. The run generated demo credentials and keys, provisioned the historical fixtures before starting Consolidation, built the backend images and Angular bundle, and passed the infrastructure and frontend integration smokes. Both backends served OpenAPI and Swagger UI on their loopback ports. Nginx returned HTTP 404 for M2M, management and OpenAPI routes. Maven passed 15 unit and 19 PostgreSQL integration tests, Angular passed five tests, and the risk gate passed its ten unit tests.

## Requirement evidence

| Requirement | M12 verification |
|---|---|
| FR-001, FR-002 | PostgreSQL integration checks cover signed values, immutable movements, atomic retry with the same idempotency key and closure contention. The same-origin smoke exercises credit and debit with values that require lossless JSON. |
| FR-003 | Consolidation integrates chronological closure, signed arithmetic, empty days, matching replays and a persistent divergence block. The outage exercise checks automatic recovery against actual persisted D-1 data. |
| FR-004 | D-1 and period reports use local balances. The same-origin smoke checks the D-1 amounts, a period missing the current day and profile restrictions. |
| FR-008 | JWT login and access restrictions are covered by the backend tests and same-origin smoke. Direct backend OpenAPI is documented, and Nginx exposes the public API allowlist. |
| NFR-001 | The Compose exercise stops only Consolidation. Fresh login and exact read-back of both new movements verify the isolation boundary. |
| NFR-002, NFR-003 | The post-remediation run uses k6 2.4.0 through Nginx. See the measurements below. |
| NFR-004 | The PostgreSQL suite verifies update, delete and truncate restrictions on movements, immutable balances, lock timeout recovery, one persisted row for concurrent retries, closure waiting for an admitted write, and persistent blocking on divergence. |

The supported profile actions use RBAC. Optional preliminary balances, audit reports and user administration remain outside scope. See the [historical integrity evidence](quality-and-performance.md#nfr-004--passed-in-the-existing-postgresql-tests) for the existing deterministic lock checks.

## Decisions and trade-offs

| Decisions | Benefit and consequence |
|---|---|
| ADR-001, ADR-003, ADR-005 | Entries stays independent of Consolidation. Each service owns a separate database with separate roles. Consolidation depends on Entries for authenticated close and read operations. Both databases share the demo PostgreSQL instance and its failure domain. |
| ADR-006, ADR-008, ADR-009 | Reports read precomputed balances and avoid synchronous calls to Entries. Sequential replay preserves the running balance and increases catch-up time when many days are pending. The demo exercises a single scheduler. |
| ADR-007, ADR-013 | Immutable records and financial-day locks keep accepted writes in the final balance. Contention can delay closure or return a retryable error. A matching idempotency key reuses the result. A divergence requires operator investigation. |
| ADR-012, ADR-014 | Local RS256 verification and scoped M2M tokens limit cross-service dependencies. User permission changes take effect for newly issued tokens and existing tokens remain usable until expiry. |

See the [decision register](04-solution-strategy.md#6-architecture-decisions) for alternatives and requirement links.

## Post-remediation outage and load

With only Consolidation stopped, Nginx returned HTTP 502 for D-1. A fresh employee login returned HTTP 200. Entries accepted a credit of 19.87501 and a debit of −7.12509 with HTTP 201, and GET returned both exact amounts during the outage. After the scheduler restarted, D-1 returned HTTP 200 for 2026-12-15 with an ending balance of 100.25. Both outage entries remained unchanged. [Service state](evidence/m12/outage-services.json), [outage responses](evidence/m12/outage.json), [recovery response](evidence/m12/recovery.json).

On 2026-12-16, k6 2.4.0 sent 50 requests/s for 60 seconds through Nginx with a 2-second timeout and a JWT obtained before load. All **3,000 of 3,000 requests succeeded** (minimum 2,850). Effective throughput was **50 successful requests/s**. There were zero losses, including HTTP, communication, timeout, content and dropped iterations. Each success required HTTP 200 and the expected persisted report. [k6 summary](evidence/m12/k6-report.json).

| Latency (ms) | p50 | p95 | p99 | Maximum |
|---|---:|---:|---:|---:|
| Client wall clock | 5.00 | 7.00 | 10.00 | 25.00 |
| k6 HTTP duration | 4.41 | 6.79 | 8.89 | 20.49 |

The tagged Spring server timer recorded 3,000 additional observations and 8.3087 additional seconds, for a **2.77 ms mean**. The **94.07 ms rolling maximum** already included preflight and stayed unchanged. It bounds the observed server processing time below the **1,500 ms budget** for this run. The client latency includes more than server processing. A hard server deadline was outside this measurement. [Timer before](evidence/m12/server-before.json), [timer after](evidence/m12/server-after.json).

The generator and services shared an isolated Compose network on Docker Desktop 29.10.1 (Compose 5.8.1) with WSL2, 10 logical CPUs, 7.76 GiB of engine memory and PostgreSQL 17.7. The benchmark generated no concurrent writes and used one warm D-1 balance. [Environment](evidence/m12/environment.txt), [images](evidence/m12/images.txt).

The first rerun was invalid because the executor dispatched 3,001 iterations at the 60-second boundary. The runner now excludes callbacks starting at or after the end of the scheduled window. The verified rerun retained the rate, duration, timeout, success threshold and complete-accounting check. The [first summary](evidence/m12/first-attempt-k6-report.json) is preserved for diagnosis. Use the [M9 runner instructions](quality-and-performance.md#reproduce) to repeat the scenario. The [original M9 evidence](evidence/m9/) remains unchanged.

## Limitations and production evolution

- [ADR-015](../architecture/adr/015-temporary-local-demo-vulnerability-acceptance.md) authorizes only 23 distinct HIGH and CRITICAL findings for local demonstration. Two CRITICAL Spring MVC findings affect both runtime inventories and 21 HIGH findings affect the npm development toolchain. The M12 Trivy scan matched those exact exceptions, and the strict gate blocked all 23 on the same inventories. The additional npm audit reported one HIGH package entry, the development dependency `tar` 7.5.24, grouping 21 HIGH advisories. The decision expires on **2027-01-15 at 22:05 BRT**. Production deployment is prohibited. Review the patched Spring support path and update the npm toolchain to resolve the remaining findings, then rerun the strict gate. See the [remediation review](vulnerability-remediation.md).
- The application dependency scan covers resolved Java runtime inventories and the npm lockfile. Base-image operating-system vulnerability coverage remains outside that scan. Gitleaks found no matches in the local tree or the 25 scanned commits. Credentials, JWT keys and local scanner outputs use ignored paths. Repository documentation links resolved. The existing ADR and principle templates, glossary, empty introduction sections and migration directory markers are scaffolding outside the demo path.
- The local deployment exercises one PostgreSQL instance, one scheduler and one warm D-1 fixture. Sustained write load during day closure, multi-replica coordination, failover, backup restoration and disaster recovery remain unverified. For production, validate database isolation and availability, scheduler coordination, operational recovery from divergence, TLS, key and credential rotation, and monitoring access controls.
- The clone used the local repository. Hosted GitHub Actions, external deployment and manual browser interaction were outside the M12 checks. The browser-facing smoke checks the page, assets and API flows through Nginx. See [operational monitoring and diagnosis](devsecops-and-observability.md).

## Five-minute demonstration

Use a fresh, running demo provisioned with the [Quick Start](../README.md#quick-start). Build and startup take place before the timed demonstration. Obtain passwords privately from `.env.demo`.

| Time | Demonstration |
|---|---|
| 0:00–1:00 | Open the [local frontend](http://127.0.0.1:18080) and sign in as `funcionario`. Show the **Lançamentos** form and the available actions for that profile. |
| 1:00–2:00 | Submit a credit for today with **Crédito**, an amount of `19,87`, and a Portuguese description. Submit a debit with **Débito** and `7,12`. Show the confirmation and signed amounts. |
| 2:00–3:00 | Sign out and sign in as `gestor`. Select **Consultar D-1** and show R$ 125,50 in credits, −R$ 25,25 in debits and R$ 100,25 ending balance. The scheduler computed the historical balance from fixtures during startup. |
| 3:00–4:00 | Query a period spanning the seed date and today. Point out the persisted historical balance and the notice that today has yet to be consolidated. For a demo created on a previous date, include its original seed date in the selected period. |
| 4:00–5:00 | Use the [C4 views](04-solution-strategy.md#architecture-diagrams) and the [M12 measurement](#post-remediation-outage-and-load) to show where the outage and load checks ran. State the local-only scope of the residual risk decision. |
