# Deployment and Runtime

## Status

**Development configuration implemented; production runtime not fully verified.**

## Development Compose

`docker-compose.yml` defines local PostgreSQL, Keycloak PostgreSQL, Redis, RabbitMQ and development Keycloak services. It is development-oriented and should not be described as production deployment.

Redis is bound to loopback for local host access and should be reachable from containerized backends through the Compose network rather than a public host port. Redis access is configured with `REDIS_PASSWORD`; supply the value externally and do not commit/stage production credentials. RedisInsight remains on a development profile and loopback binding.

The Redis-backed project-template cache is optional. When disabled or unavailable, project-template reads must continue to use PostgreSQL.

RabbitMQ is used only for asynchronous workspace-invitation email. Its AMQP and management ports are bound to loopback for local access. Start the existing application infrastructure with `docker compose up -d postgres keycloak-postgres redis rabbitmq keycloak`, then start the backend from this directory with `.\mvnw.cmd spring-boot:run`. Set `RESEND_API_KEY`, `RESEND_FROM_EMAIL`, and a stable Base64-encoded 32-byte `INVITATION_EMAIL_ENCRYPTION_KEY` in the ignored `.env` first. The backend can start without Resend credentials, but delivery failures are retried and ultimately dead-lettered; they are never reported as sent.

The RabbitMQ management UI is available only on the local host at `http://localhost:15672`. The durable DLQ retains exhausted messages. After fixing the configuration/provider issue, replay an event through the PostgreSQL outbox (do not use the management UI's same-queue "requeue" action):

```sql
BEGIN;
UPDATE workspace_invitation_email_delivery
SET status = 'FAILED', processing_started_at = NULL, last_error = NULL
WHERE event_id = :event_id AND status <> 'SENT';
UPDATE workspace_invitation_email_outbox
SET status = 'PENDING', next_attempt_at = now(), attempts = 0, last_error = NULL
WHERE event_id = :event_id AND status IN ('PUBLISHED', 'FAILED');
COMMIT;
```

The scheduled publisher will republish the encrypted payload. Keep the old DLQ record for diagnosis; the stable event ID is also sent to Resend as its idempotency key.

## Production override

`docker-compose.prod.yml` is a production-oriented override candidate and pins Keycloak 26.8.0 with `start`. Required database, realm, TLS, proxy and secret configuration must be supplied externally.

## Health and shutdown

Spring Actuator health exposure and probes are configured. Server graceful shutdown is configured in application YAML. Runtime liveness/readiness and shutdown behavior require deployment tests.

## Keycloak runtime

Verify:

- Pinned image
- Production `start`
- Realm/client/audience configuration
- Database persistence
- Restart behavior
- Issuer/audience
- Management health/readiness
- Application connectivity

## TLS and cookies

TLS, reverse proxy, hostname, secure-cookie, HttpOnly and SameSite behavior must be tested on an isolated real HTTPS endpoint. Compose syntax or HTTP-only runtime evidence is insufficient.

## Important source references

- `docker-compose.yml`
- `docker-compose.prod.yml`
- Dedicated Phase 11 runtime/test Compose files were not present in the current backend checkout and should not be assumed to exist.
- `src/main/resources/application.yaml`

## Known limitations

Production readiness is blocked where runtime credentials, infrastructure or TLS evidence is unavailable.
