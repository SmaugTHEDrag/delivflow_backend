# Testing

## Status

**Implemented:** unit, security, repository and integration test source exists. **Partial:** PostgreSQL normal-suite behavior and runtime evidence must be distinguished.

## Backend

Backend tests cover auth, Keycloak integration, security routes, workspace/project services, deliverables, invoices/payments, notifications, project templates and some repositories.

PostgreSQL-gated tests require `DELIVFLOW_TEST_POSTGRES_URL`, username and password variables and an isolated database. No Phase 11 PostgreSQL runner or Phase 11 test Compose file is present in the current backend checkout, so the repeatable harness described in earlier work is not currently available from this repository state.

Do not run PostgreSQL integration tests against existing development/shared databases.

Redis unit tests exercise cache hit/miss/fallback and key behavior. Redis integration tests use an isolated Testcontainers Redis instance; Docker must be available for those tests. Redis integration tests must not use the developer/shared Redis database.

Project-template cache integration coverage includes JSON serialization, TTL expiry, workspace isolation and Redis outage behavior where the environment can provide isolated infrastructure.

Workspace invitation email tests cover AES-GCM payload confidentiality/tamper detection, Resend HTTP behavior through a mock server, and an isolated PostgreSQL 17 + RabbitMQ 4 Testcontainers integration. Run `.\mvnw.cmd -Dtest=InvitationEmailPayloadCipherTest,ResendInvitationEmailClientTest,InvitationEmailInfrastructureIntegrationTest test` to execute these tests. The infrastructure integration test skips when Docker is unavailable and never connects to developer databases or brokers.

RabbitMQ listener retries are bounded and rejected messages route to the durable invitation-email DLQ. Resend receives a stable event ID as an idempotency key. A process crash in the external-send/database-ack window remains an at-least-once delivery boundary; retries use the same provider key.

## Frontend

The frontend has Vitest component/API tests and TypeScript/build scripts.

## Important source references

- `src/test/java/com/example/delivflowbackend/`
- PostgreSQL-gated test classes under `src/test/java/com/example/delivflowbackend/`
- frontend `src/**/*.test.ts` and `src/**/*.test.tsx`
- frontend `package.json`

## Evidence rules

- Passing unit tests do not prove production runtime behavior.
- Skipped PostgreSQL tests must be reported as skipped, not passed.
- Compose syntax is not container runtime evidence.
- SQL-count tests require actual PostgreSQL/Hibernate instrumentation.
