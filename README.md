# montra-api

Web API for Montra (receipts and expenses). It is a Spring Boot + Kotlin app. In AWS it runs as a GraalVM native Lambda behind API Gateway. Locally it runs as a plain Spring Boot app on Tomcat.

## Run locally

### Prerequisites

- JDK 21 (the Maven wrapper is included, so you don't need to install Maven)
- Docker (for the local Postgres)
- AWS credentials in your shell (for example `AWS_PROFILE=...` or SSO), with read access to SSM Parameter Store under `/montra/api/` in `eu-central-1`
- The sibling repo `montra-receipt-processor` checked out next to this one at `../montra-receipt-processor`. It holds the Flyway migrations that create the schema.

### 1. Start Postgres

```bash
docker compose up -d
```

This starts Postgres 16 on `localhost:5432` (user, password and database are all `postgres`). On first start it applies every migration from `../montra-receipt-processor/db/migration` and creates the `montra` schema.

The scripts only run when the volume is empty. After a new migration is added, you get `column ... does not exist` errors until you either:

- apply just the new script and keep your data (replace `V8__currency.sql` with the new file's name):

  ```bash
  docker compose exec -T postgres psql -U postgres -v ON_ERROR_STOP=1 \
    -f /docker-entrypoint-initdb.d/V8__currency.sql
  ```

- or wipe everything and re-apply all migrations: `docker compose down -v && docker compose up -d`.

### Seed demo data (optional)

```bash
./scripts/seed-local.sh [user-id]   # default user-id: test-user
```

Inserts 20 receipts over the last ~50 days. They cover most categories, a refund, a receipt needing review, and a few EUR and GBP ones. Use the same value as your `X-User-Id` header. It is safe to re-run, since it replaces that user's previous `SEED-*` receipts and leaves other data alone.

### 2. Start the app

```bash
./mvnw spring-boot:test-run
```

- The local setup lives in `src/test` (`com.urosvesic.montra.api.local`: `LocalApiApplication`, `LocalSecurityConfig`, `LocalCorsConfig`, `LocalUserHeaderFilter`, plus `application-local.yml`), so none of it ships to Lambda. `test-run` puts Tomcat on the classpath and starts `LocalApiApplication`.
- In IntelliJ you can run `LocalApiApplication.kt` directly (working directory = project root).
- The app listens on <http://localhost:8080>.

### 3. Call it

The `local` profile has no JWT authorizer. It trusts an `X-User-Id` header, which stands in for the Cognito `sub`:

```bash
curl -H 'X-User-Id: <cognito-sub>' 'localhost:8080/expenses?month=2026-11'
```

Every query is scoped by that user id. Pick any value for a fresh local DB, or use your real `sub` to match your data.

The frontend (`app/cognito-sign`) reads its API URL from `VITE_API_URL`. It sends a Cognito token, not `X-User-Id`, so it can't authenticate against the local profile as is. Use curl, or another HTTP client that can set the header, for local testing.

### Configuration

| What | Local default | Override |
|---|---|---|
| DB host / port / name | `localhost` / `5432` / `postgres` | `DB_HOST`, `DB_PORT`, `DB_NAME` |
| DB user / password | `postgres` / `postgres` | `DB_USER`, `DB_PASSWORD` |
| Jev (TypeSafe) API key | SSM `/montra/api/typesafe-api-key` | see below |
| Attachments bucket | `montra-receipts-288761758415` | `MONTRA_ATTACHMENTS_BUCKET` |
| AWS region | `eu-central-1` | `AWS_REGION` |

Parameter Store is still loaded in the `local` profile, so the app needs working AWS credentials at startup. The attachment endpoints also use your AWS credentials to presign S3 URLs.

To run without Parameter Store (categorization and attachments won't work, but the rest does), skip the import and provide a dummy key:

```bash
MONTRA_CONFIG_IMPORT="optional:aws-parameterstore:/montra/api/" \
  ./mvnw spring-boot:test-run -Dspring-boot.run.jvmArguments="-Dtypesafe-api-key=dummy"
```

This offline variant has not been verified. If it fails, use the normal run with AWS credentials.

### Tests and lint

```bash
./mvnw test
```

ktlint runs as part of the build.

## Build and deploy (Lambda)

```bash
./build-native.sh   # native arm64 binary built in Docker -> target/function.zip
./deploy.sh         # build, upload to the artifacts bucket, publish a version, move the `live` alias
SKIP_BUILD=1 ./deploy.sh   # deploy the existing target/function.zip
```

`deploy.sh` needs AWS credentials with access to the Lambda function and the artifacts bucket.
