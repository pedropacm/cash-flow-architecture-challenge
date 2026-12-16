# Project bootstrap

The workspace contains two independent Spring Boot applications in `backend/` and an Angular application in `frontend/`. PostgreSQL hosts separate `entries` and `consolidation` databases with distinct roles and passwords. Each service has its own Flyway migration directory.

## Build

Use Java 21 and Node.js 24 with npm.

```sh
(cd backend && ./mvnw -B -ntp verify)
(cd frontend && npm ci && npm run build)
```

## Run and verify

Use Docker with Compose, Bash, curl, and jq. Copy `.env.example` to `.env` and set distinct local passwords. Keep `.env` private. Follow the [entries provisioning instructions](financial-entries.md) and [consolidation configuration](consolidation.md) to configure authentication, the shared financial calendar, and existing database volumes. Database initialization runs only when the Compose volume is empty.

```sh
docker compose up --build --detach
bash tests/smoke/bootstrap.sh
docker compose down
```

The smoke test checks both health endpoints, the frontend response, database access and isolation, and the version of k6. k6 2.4.0 runs in Docker and is available on demand with `docker compose run --rm k6 version`.

| Component | Default URL |
|---|---|
| Frontend | http://127.0.0.1:8080 |
| Entries health | http://127.0.0.1:8081/actuator/health |
| Consolidation health | http://127.0.0.1:8082/actuator/health |

To change a host port, export `FRONTEND_PORT`, `ENTRIES_PORT`, or `CONSOLIDATION_PORT` before launching Compose and running the smoke test.

The infrastructure smoke test covers application startup and database connectivity. See the service documentation for the Entries and Consolidation APIs and their integration tests.

## Validation record

- The Maven Wrapper packaged both Spring Boot applications with Java 21.
- The Angular build completed on Node.js 24 using the project's locked dependencies.
- The Compose configuration passed validation with the test profile enabled.
- A fresh Compose project built all three application images and passed the smoke test. Both health endpoints reached `UP`, the frontend returned its application shell, each database role connected to its own database and was denied access to the other, and the k6 container reported version 2.4.0. The temporary containers, network, and database volume were removed.
- GitHub Actions execution has not been verified remotely.
