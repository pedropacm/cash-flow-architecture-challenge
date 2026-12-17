# Cash Flow Management

Record credits and debits, close financial days, and view daily and period balances. Angular talks to two independent Java 21 and Spring Boot services through a same-origin Nginx proxy. Entries owns movements, financial days, and user authentication. Consolidation processes ended days in order over authenticated REST and serves reports directly from its own PostgreSQL database. Docker Compose runs both databases on one PostgreSQL instance.

## Quick start

Use Linux or WSL with Bash, Git, Docker with Compose, OpenSSL, curl, jq, Python 3 with `bcrypt`, and time-zone data. Confirm that `docker version` can reach the daemon. Java 21 and Node.js 24 with npm are needed only to run the host-side builds and tests.

```sh
git clone https://github.com/pedropacm/cash-flow-architecture-challenge.git
cd cash-flow-architecture-challenge
# If reviewing an unmerged increment, check out the supplied revision before running setup.
python3 -m venv .venv
. .venv/bin/activate
python3 -m pip install bcrypt==5.0.0
bash scripts/setup-local.sh --demo
```

If `import bcrypt` already works in your Python environment, skip the virtual environment and package installation. The [setup script](scripts/setup-local.sh) creates an ignored `.env.demo` with local database, service and demo-user credentials. It creates a BCrypt hash for the service identity and a 2048-bit RSA key pair under `secrets/demo/`. Entries receives the private key and Consolidation receives the public key. The demo calendar starts yesterday in `America/Sao_Paulo`. Setup preserves existing configuration and keys, and refuses to recreate missing credentials when a project volume already exists.

### Demonstrate entries and consolidation now

Start Entries first so the historical fixtures exist before the scheduler starts. The demo uses Compose project `cashflow-demo` and separate ports and storage.

```sh
docker compose --env-file .env.demo -p cashflow-demo up --build --detach entries frontend
curl --fail --silent --show-error --retry 25 --retry-delay 2 --retry-all-errors --max-time 5 \
  http://127.0.0.1:18081/actuator/health
bash scripts/provision-demo-users.sh --demo
docker compose --env-file .env.demo -p cashflow-demo up --build --detach consolidation
```

1. Open [the demo frontend](http://127.0.0.1:18080). Open `.env.demo` privately in your editor to obtain the passwords. Do not share or commit that file.
2. Sign in as `funcionario` using `DEMO_EMPLOYEE_PASSWORD`. Register a **Crédito** or **Débito** for today. Use a positive amount in the form and let the selected type determine the sign.
3. Sign out and sign in as `contador` or `gestor` using `DEMO_ACCOUNTANT_PASSWORD` or `DEMO_MANAGER_PASSWORD`. In **Relatórios**, select **Consultar D-1**. After startup recovery closes and consolidates the seeded day, expect R$ 125,50 in credits, −R$ 25,25 in debits, and R$ 100,25 as the final balance.
4. Query a period from the seed date in `.env.demo` through today to see the existing balance and the notice about unconsolidated days. If you reopen the demo on a later date, use a period containing the original seed date to find the seeded balance.

The fixture runs only through the explicit demo command. It inserts immutable movements for an ended day in the isolated database. The regular scheduler closes and reads that day through M2M, then computes and persists the balance. Today's UI entry follows the normal financial-day rules.

Stop the demo while retaining its data:

```sh
docker compose --env-file .env.demo -p cashflow-demo down
```

### Local workspace without historical fixtures

Run `bash scripts/setup-local.sh` to create `.env` and keys under `secrets/`. It defaults to a start date of today. For an existing workspace, retain its original credentials and calendar. PostgreSQL initialization runs only for a new volume. If an existing volume predates the runtime role, follow [Entries provisioning](docs/financial-entries.md#local-provisioning).

```sh
docker compose up --build --detach
curl --fail --silent --show-error --retry 25 --retry-delay 2 --retry-all-errors --max-time 5 \
  http://127.0.0.1:8081/actuator/health
bash scripts/provision-demo-users.sh
```

The normal frontend is at http://127.0.0.1:8080. The account script reads setup-generated demo passwords privately or prompts without echoing. Existing accounts are preserved.

| Interface | Normal ports | Demo ports |
|---|---|---|
| Angular | [8080](http://127.0.0.1:8080) | [18080](http://127.0.0.1:18080) |
| Entries Swagger UI | [8081](http://127.0.0.1:8081/swagger-ui.html) | [18081](http://127.0.0.1:18081/swagger-ui.html) |
| Consolidation Swagger UI | [8082](http://127.0.0.1:8082/swagger-ui.html) | [18082](http://127.0.0.1:18082/swagger-ui.html) |

Both backends publish the OpenAPI document at `/v3/api-docs`. Nginx forwards the public application routes only. See [Entries](docs/financial-entries.md#api-behavior) and [Consolidation](docs/consolidation.md#reports) for contracts.

## Tests

Run the Maven Wrapper with Docker available for Testcontainers. The frontend uses Node.js 24 and npm.

```sh
(cd backend && ./mvnw -B -ntp verify)
npm --prefix frontend ci
npm --prefix frontend test
npm --prefix frontend run build
```

On the day a fresh demo is created, run the integrated smoke test against that disposable data. Run `npm --prefix frontend ci` on the host first so the Node smoke test can import the frontend dependencies. The smoke test creates sample entries.

```sh
COMPOSE_ENV_FILES=.env.demo ENTRIES_PORT=18081 CONSOLIDATION_PORT=18082 FRONTEND_PORT=18080 \
  bash tests/smoke/bootstrap.sh
SMOKE_EXPECT_DEMO_HISTORY=1 node --env-file=.env.demo frontend/tests/integration-smoke.mjs
```

The [GitHub Actions workflow](.github/workflows/bootstrap.yml) runs the builds, tests, isolated demo smoke and security gates, and publishes their reports. The infrastructure smoke checks the pinned k6 2.4.0 binary without generating load. See the [M9 quality report](docs/quality-and-performance.md) to reproduce the outage and load scenarios, and the [requirements and evidence matrix](docs/README.md#rastreabilidade-da-implementação) for coverage.

## Monitoring and security

See [DevSecOps and observability](docs/devsecops-and-observability.md) for the optional Prometheus/Grafana profile, request diagnosis, scanner reports and API access policies. Monitoring endpoints stay outside the frontend proxy.

The standard dependency command (`bash scripts/security-review.sh dependencies`) is strict. The CI demonstration uses `bash scripts/security-review.sh dependencies-demo` and applies only the 23 exact exceptions in [ADR-015](architecture/adr/015-temporary-local-demo-vulnerability-acceptance.md), with expiry on 2027-01-15 at 22:05 BRT. Reports retain the original Trivy severities. New findings, scanner errors, inventory gaps, expired exceptions and version drift still fail the gate. **Production deployment of this baseline is prohibited.**

## Architecture and limits

- The [final architecture assessment](docs/architecture-assessment.md) records the post-remediation benchmark, delivery limits, and a five-minute demo script.
- The [target architecture](docs/04-solution-strategy.md), [C4 views](docs/04-solution-strategy.md#architecture-diagrams), [architectural principles](architecture/principles/README.md), and [ADRs](architecture/README.md#architecture-decision-records) describe the implementation boundaries.
- Local deployment has one PostgreSQL instance and one consolidation scheduler. TLS, centralized secret management, distributed scheduling, and database high availability belong to production deployment. Keep credentials and RSA keys outside version control. Logs carry correlation IDs and Actuator provides health endpoints.
- Entries and balances are immutable. A persistent discrepancy blocks further consolidation and requires operator investigation. The browser clears its in-memory JWT and pending retry keys when the page reloads. JWT revocation and refresh are outside the current scope.
- User administration, audit reports, and preliminary balances are outside the delivered scope. The benchmark covers one persisted daily balance and one scheduler in the local demo. Production capacity and lock-wait distributions under sustained write load remain unverified. The M12 checks ran locally.

## Author

Pedro Melo
