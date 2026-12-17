# DevSecOps and observability

## Local monitoring

Use the [Quick Start](../README.md#quick-start) first. With the default `.env` project running, enable the optional profile:

```sh
bash scripts/setup-observability.sh
docker compose --env-file .env --env-file .env.observability --profile observability up -d
```

For the isolated demo, substitute `--env-file .env.demo -p cashflow-demo` for `--env-file .env`. Continue passing both env files while the profile is enabled. Open [Grafana](http://127.0.0.1:3000) and sign in as `admin` using the generated password in `secrets/observability/grafana-password`. The setup script creates ignored, private files and preserves existing credentials. Set `GRAFANA_PORT` if port 3000 is already taken.

Prometheus scrapes both services every 10 seconds using a dedicated Basic credential and never publishes a host port. Only Grafana joins the monitoring network alongside Prometheus. Grafana binds to loopback and requires authentication. Both backend scrape routes accept only the dedicated identity, and only if a BCrypt hash has been configured. The default Actuator exposure remains health only. The frontend proxy forwards no Actuator or M2M endpoint. The default local setup keeps monitoring data in the service containers, so recreating those containers clears collected samples and runtime dashboard edits. The dashboard and data source are restored from their provisioned files.

The **Cash Flow Overview** dashboard shows scrape availability, public API requests per second, p95 request time, public API 5xx ratio, heap use and live JVM threads. Generate report or login traffic and allow at least two scrapes before evaluating the rate panels. A panel with no traffic may show no value. SLF4J and Logback attach the existing `X-Correlation-ID` to app logs. Copy the response ID when reporting an issue, without copying authorization headers or cookies.

- To inspect backend health, open the Entries and Consolidation `/actuator/health` endpoints on their documented loopback ports. These endpoints remain available without monitoring.
- To check collection, use Grafana Explore with `up{job="cash-flow"}`. A zero value means the scrape failed. Check the service logs and confirm the correct monitoring env file was included.
- If the API is slow with targets up, inspect throughput, p95 and 5xx together, then use the correlation ID to locate the backend log event. For a stuck consolidation, check pending days and the persistent divergence record as described in [Consolidation](consolidation.md#divergence-handling).
- With the profile running, `python3 tests/smoke/observability.py` verifies both scrapes, metrics, dashboard provisioning, anonymous denial and frontend route isolation. Set `GRAFANA_PORT`, `FRONTEND_PORT`, `ENTRIES_PORT` and `CONSOLIDATION_PORT` when testing a nondefault layout.

## CI and security checks

The [GitHub Actions workflow](../.github/workflows/bootstrap.yml) runs the existing Maven, Angular and Compose checks, adds the monitoring smoke to the isolated demo, and publishes JUnit XML, smoke logs and scanner reports. MockMvc request dumps are disabled in the authentication integration tests so a failing assertion does not print full request headers or bodies. The Docker build uses a shared BuildKit Maven cache and separately initializes the pinned Wrapper distribution with up to three attempts. It runs the requested Maven goals once and returns their exit code. GitHub Actions' Java setup caches Maven dependencies across hosted runs. The Docker mount is reused by builds on the same builder.

```sh
bash scripts/security-review.sh secrets
(cd backend && ./build-with-wrapper.sh verify)
bash scripts/security-review.sh dependencies
```

[Gitleaks](https://github.com/gitleaks/gitleaks) checks the visible worktree and Git history and exports only redacted finding metadata. The dependency scan uses [CycloneDX Maven inventories](https://cyclonedx.github.io/cyclonedx-maven-plugin/) of the resolved Java runtime graph and the npm lockfile, including development packages. [Trivy](https://trivy.dev/docs/latest/target/sbom/) scans both inventories and the lockfile, and the workflow publishes the inventories with the findings. Reports include discovered severities and the dependency gate fails on high or critical findings. A scanner error or incomplete inventory is also a failure. Reports are written beneath `test-results/security` by default.

The scan covers application libraries rather than base-image operating-system packages. It depends on the available advisory database and does not prove a finding is reachable. The Compose configuration is for local use. Production needs TLS, restrictive network policies, secret injection and rotation, and a dedicated monitoring boundary. No external deployment step was added.

## API access and corporate gateway evolution

The Springdoc contracts are published on the backend loopback ports at `/v3/api-docs`. Public application endpoints remain URI-versioned under `/api/v1`, with centralized RS256 JWT issuance and local signature, issuer, audience, expiry and profile validation. Entries uses separate M2M Basic credentials only to issue the short-lived service JWT. Closing and reading a closed day require distinct scopes. Nginx forwards an allowlist of public application routes. Scraping uses a different identity and provides no business API access.

An Apigee integration could import and review the public OpenAPI contract, then expose an API product with explicit versions and quotas. Use [VerifyJWT](https://docs.cloud.google.com/apigee/docs/api-platform/reference/policies/verify-jwt-policy) for early token checks, [Quota](https://docs.cloud.google.com/apigee/docs/api-platform/reference/policies/quota-policy) for consumer allowances and [SpikeArrest](https://docs.cloud.google.com/apigee/docs/api-platform/reference/policies/spike-arrest-policy) for burst protection. Preserve the backend RBAC and data checks. Forward the correlation and idempotency headers and preserve RFC 9457 bodies and response status codes. Keep M2M routes, signing credentials, Swagger administration and management endpoints on separate private infrastructure, outside the public API product. Avoid logging JWTs, login payloads and secrets. No gateway is deployed by this project.

## Local review evidence

- Gitleaks reported no matches in the working tree or the 21 scanned commits. This result is limited to the checkout and scanner rules used. Keep credentials in ignored local files and pass authorization in headers, never in URLs.
- The first Trivy pass reported 104 npm findings (2 critical, 51 high, 43 medium, 8 low) and revealed that filesystem mode did not inventory the packaged Java archives. The critical npm matches were `CVE-2026-102992` in `piscina` 5.1.4 and `CVE-2026-140097` in `vite` 7.3.1. The final gate scans the npm lockfile and each service’s resolved Maven runtime inventory, avoiding the separate Java archive index. Review the advisory fixes with the existing Angular/toolchain constraints before upgrading. No finding is waived or silently ignored.
- The M9 benchmark evidence remains available in the [quality report](quality-and-performance.md#nfr-002-and-nfr-003--load-results). Only sanitized files are retained in the repository. It is historical evidence from M9, with no new load claim for the observability profile.
- The isolated Compose smoke passed with Prometheus 3.17.0 and Grafana 13.4.0. Both targets reported `up=1`, exposed JVM metrics and HTTP histograms with valid scraper credentials, and rejected missing or incorrect credentials. The provisioned Grafana dashboard returned six panels only after authentication. Nginx returned HTTP 404 for the monitored management and internal routes, while backend health and the authenticated frontend flow still passed.
- The Maven Wrapper retry test confirmed bounded initialization attempts and a single build invocation that propagated its failure code. The Docker build used Maven 3.9.11 and reused the Wrapper cache between application images. All 34 Maven tests and five frontend tests passed locally, and the frontend test command produced JUnit XML. The remote GitHub Actions run was not verified.

### Vulnerability gate result

On 2026-12-16 local time, Trivy 0.68.2 scanned 105 Java components per service inventory and 495 npm components. The gate returned exit status 1 from the high/critical finding check. Counts below are deduplicated by advisory ID, package and installed version.

| Inventory | Critical | High | Medium | Low |
|---|---:|---:|---:|---:|
| Maven runtime dependencies, shared across the two backend services | 10 | 28 | 30 | 9 |
| npm lockfile, including development dependencies | 2 | 51 | 43 | 8 |
| Total unique findings | 12 | 79 | 73 | 17 |

The raw per-service reports count shared findings twice (22 critical and 107 high across the three reports). Critical Java matches include `CVE-2026-22732` in Spring Security Web 6.5.7, `CVE-2026-41293` in Tomcat Embed Core 10.1.49, and `CVE-2026-47884` and `CVE-2026-47890` in Spring Web MVC 6.2.14. Prioritize evaluating supported Spring Boot updates and the npm toolchain updates in a dedicated remediation change, then rerun the gate. Trivy warned about unsupported auxiliary hash algorithms in the SBOM; it still inventoried the components and inspected their dependency coordinates. The reports do not establish application exploitability or verify each binary digest.

The [M10.1 remediation review](vulnerability-remediation.md) records the subsequent compatible upgrades, before-and-after inventory, and outstanding risks. The M10 figures above are kept as baseline evidence.

### M10.2 — Temporary local demo acceptance

[ADR-015](../architecture/adr/015-temporary-local-demo-vulnerability-acceptance.md) authorizes exactly 23 HIGH or CRITICAL findings for the local demonstration until 2027-01-16 01:05 UTC (2027-01-15 22:05 BRT). The [policy file](../infrastructure/security/adr-015.json) names each CVE and matches it against the installed dependency version, ecosystem, inventory and scanner severity. The tar exception also requires development-only scope. The normal `dependencies` command remains strict, and CI opts into `dependencies-demo` solely to validate the local demonstration. No production deployment is authorized.

```sh
python3 -B -m unittest discover -s tests/security
bash scripts/security-review.sh dependencies-demo
# Strict baseline check. The residual findings still cause exit status 1.
bash scripts/security-review.sh dependencies
```

All three raw Trivy JSON reports and both SBOMs remain intact. The separate `dependency-gate.json` records the decision, accepted and blocked findings, and the original severity counts. Four raw CRITICAL occurrences represent two Spring MVC CVEs seen in both services, and the 21 npm HIGH occurrences are distinct. Scanner errors and missing or partial inventories cause a hard failure. The demo gate also rejects an expired decision, version drift, scope drift and new HIGH or CRITICAL findings, even if a new CVE affects an already accepted package.

Local verification ran ten gate tests, a fresh Trivy scan in each scope, and a simulated scanner outage. The demo scan passed with 23 distinct accepted findings and no blocked findings. The strict scan returned exit code 1 with the same 23 distinct findings blocked. The scanner outage also returned exit code 1. Evidence from these runs was preserved under `test-results/security/m10.2-*/`. The remote workflow was not run.
