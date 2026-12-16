# Financial entries service

The service owns financial entries, financial-day state, and credentials for users. It runs independently of the consolidation service.

## Local provisioning

Use the database passwords from `.env.example` and provision a signing key pair outside version control. The default Compose paths are in the ignored `secrets/` directory. Generate keys only when provisioning a new environment.

```sh
umask 077
mkdir -p secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out secrets/entries-jwt-private.pem
openssl pkey -in secrets/entries-jwt-private.pem -pubout -out secrets/entries-jwt-public.pem
```

In `.env`, set `ENTRIES_CONTAINER_USER` to your non-root UID and GID if they differ from `1000:1000`. Set `ENTRIES_SERVICE_PASSWORD_HASH` to the BCrypt hash of the password provisioned for the `consolidation` service identity. Use single quotes around the value in `.env` so Compose treats dollar signs literally. Provision a different secret for each environment. One way to generate a hash is `htpasswd -nBC 12 consolidation` and copy the hash after the colon. Alternatively, use an existing Python environment with the `bcrypt` package and read the password with `getpass.getpass()`.

For an existing Compose database volume, first start PostgreSQL with the new environment variables. Run the role setup script before starting entries. This preserves the existing databases and grants the runtime role access to its own database.

```sh
docker compose up --detach postgres
docker compose exec -T postgres psql -U postgres -v ON_ERROR_STOP=1 \
  -f /docker-entrypoint-initdb.d/02-create-entries-runtime-role.sql
docker compose up --build --detach entries
```

Provision initial user rows through the database owner after Flyway has run. Supply a UUID, name, email, login, BCrypt password hash, and one of the internal roles `EMPLOYEE`, `ACCOUNTANT`, or `MANAGER`. Supply those values through a private parameterized SQL session. No user administration endpoints are exposed.

## API behavior

Swagger UI is served at `/swagger-ui.html` and OpenAPI at `/v3/api-docs`.

- `POST /api/v1/user/login` accepts `login` and `password`. It returns `accessToken`, `tokenType`, and `expiresIn`. The user token has audience `cash-flow-api` and an external profile of `FUNCIONARIO`, `CONTADOR`, or `GESTOR`.
- `POST /api/v1/financial-entry` requires a user JWT and an `Idempotency-Key` header. It accepts `date`, `value`, `nature` (`CREDITO` or `DEBITO`), and `description`. It returns HTTP 201 and a `Location` header. A valid replay returns the same persisted record, including after closure. A key reused with a different payload returns HTTP 409. Clients should send decimal values directly and avoid passing them through binary floating-point arithmetic.
- `GET /api/v1/financial-entry/{id}` returns a record owned by the authenticated employee or accountant.
- `POST /internal/v1/auth/token` accepts HTTP Basic credentials for the service identity. It issues an RS256 token with audience `cash-flow-entries` and separate `financial-days:close` and `financial-entries:read-closed` scopes. Configure HTTPS and restrict internal routes at the deployment boundary outside local development.
- `PUT /internal/v1/financial-days/{date}/closure` requires the closure scope. An ended day with no activity can be closed. A repeated request preserves the original closure timestamp.
- `GET /api/v1/financial-entries/{date}` requires the closed-entry scope. It returns a list for a closed day (including an empty list) and HTTP 409 for a day that has not closed.

Set a common `FINANCIAL_START_DATE` and `FINANCIAL_ZONE` across services as described in [Consolidation](consolidation.md). Entries refuses startup when this date would omit a previously stored entry or when the configuration differs from its stored calendar. The runtime database role has insert and read access to entries. Flyway uses a separate owner credential. The database stores monetary values as PostgreSQL `numeric`, and the service uses `BigDecimal`. Creation uses a shared row lock, and closure uses an exclusive row lock on the same date. Both run in PostgreSQL transactions, with a default lock timeout of one second.

## Verify

```sh
(cd backend && ./mvnw -B -ntp -pl entries -am verify)
```

The integration suite requires Docker and starts a disposable PostgreSQL container. It provisions synthetic users, credentials, and signing keys for the test run.

The local Maven run passed 8 unit tests and 11 PostgreSQL integration tests. The integration suite covers exact decimal persistence, server-assigned identity and creation time, concurrent replay, immutable database permissions, closure and lock contention, JWT validation and scope isolation, and the OpenAPI endpoint. GitHub Actions execution has not been verified remotely.

A fresh Compose project also passed the infrastructure smoke test with temporary signing keys and separate migration and runtime credentials. The project and its test volume were removed after verification.
