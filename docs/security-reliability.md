# Security and Reliability

## Status

**Phase 11: PARTIALLY COMPLETED / BLOCKED.** Source hardening exists, but production/runtime evidence is incomplete.

## Security boundaries

- JWT issuer/audience validation
- Keycloak user-sync filter
- CORS allowlist
- CSRF protection for cookie-authenticated refresh/logout mutations
- HttpOnly refresh cookie
- Configurable Secure/SameSite settings
- Service-layer workspace/project authorization

## Actuator and shutdown

Health-only Actuator exposure, health probes and graceful shutdown are configured. Runtime liveness/readiness and shutdown behavior require deployment/runtime verification.

## Reliability

Keycloak/REST and database outages should fail predictably and not expose internal details to clients. Local in-memory caches/rate-limiters are not distributed unless explicitly replaced.

## Important source references

- `src/main/java/com/example/delivflowbackend/common/config/SecurityConfig.java`
- `src/main/java/com/example/delivflowbackend/common/security/KeycloakUserSyncFilter.java`
- `src/main/java/com/example/delivflowbackend/common/exception/GlobalExceptionHandler.java`
- `src/main/resources/application.yaml`
- `docker-compose.yml`
- `docker-compose.prod.yml` if present

## Not verified

- Production TLS/proxy/cookie runtime
- Complete authorization matrix
- PostgreSQL/Keycloak startup and failover behavior
- Runtime log destination/retention
- Production graceful shutdown
