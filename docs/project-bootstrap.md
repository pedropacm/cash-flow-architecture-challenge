# Project bootstrap

The workspace contains two independent Spring Boot applications in `backend/` and an Angular application in `frontend/`. PostgreSQL hosts separate `entries` and `consolidation` databases with distinct roles and passwords. Each service has its own Flyway migration directory.

See the [Quick start](../README.md#quick-start) for setup and provisioning, and [Tests](../README.md#tests) for verification commands.

## Validation record

- The Maven Wrapper packaged both Spring Boot applications with Java 21.
- The Angular build completed on Node.js 24 using the project's locked dependencies.
- The Compose configuration passed validation with the test profile enabled.
- A fresh Compose project built all three application images and passed the smoke test. Both health endpoints reached `UP`, the frontend returned its application shell, each database role connected to its own database and was denied access to the other, and the k6 container reported version 2.4.0. The temporary containers, network, and database volume were removed.
- GitHub Actions execution has not been verified remotely.

## Implementation review

- The local review passed 15 Java unit tests, 19 PostgreSQL integration tests, and five frontend unit tests. OpenAPI checks cover the successful entry and report schemas, the closed-day conflict, the D-1 error, and the bodyless period response.
- The Quick Start ran in a disposable Compose project. The seeded day consolidated to R$ 100,25, and the proxy smoke verified credits, debits, idempotency, permissions, and date coverage. Repeated provisioning preserved the accounts and historical movements.
- Re-running setup kept the original files unchanged. With a pre-existing demo volume and no environment file, setup refused to generate replacement credentials. Generated environment and private key files had owner-only permissions.
- Local documentation links and anchors were checked, and no committed credential or private key was found by the repository scan. No load test was executed in this review.
