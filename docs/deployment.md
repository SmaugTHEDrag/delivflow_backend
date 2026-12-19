# Deployment and Runtime

## Status

**Development configuration implemented; production runtime not fully verified.**

## Development Compose

`docker-compose.yml` defines local PostgreSQL, Keycloak PostgreSQL, Redis, RabbitMQ and development Keycloak services. It is development-oriented and should not be described as production deployment.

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
