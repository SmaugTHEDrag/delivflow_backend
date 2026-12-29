# System Architecture

## Status

**Implemented:** the repository contains a React client, Spring Boot REST API, PostgreSQL persistence and Keycloak integration.

## Components

```text
React 19 frontend
  -> Spring Boot REST API
       -> PostgreSQL
       -> Keycloak
       -> Redis (optional project-template cache)
       -> RabbitMQ (workspace invitation email)
       -> Resend (external email delivery)
```

- Frontend routing and protected routes are defined in the frontend repository under `src/routes/AppRoutes.tsx`.
- The backend exposes REST controllers under `src/main/java/com/example/delivflowbackend/*/controller`.
- JPA entities and repositories persist application profiles and business data.
- Flyway migrations define and evolve the PostgreSQL schema.
- Keycloak is the identity provider; PostgreSQL stores application profiles/business records, not Keycloak credentials or tokens.
- Redis is optional disposable cache storage. PostgreSQL remains the source of truth, and Redis cache hits do not bypass Spring Security/workspace authorization.
- Workspace invitation email remains inside the modular monolith: invitation creation stores an encrypted event in the PostgreSQL transactional outbox; a scheduled publisher sends confirmed messages to RabbitMQ; a backend listener delivers them through Resend. Keycloak continues to own authentication and account email verification.
- Invitation tokens remain hashed in the invitation table and are encrypted in the outbox and broker payload using `INVITATION_EMAIL_ENCRYPTION_KEY`. Keep this key stable while events are pending or in RabbitMQ; rotate it only after draining or deliberately re-encrypting outstanding events.

## Redis project-template cache

Project-template list/detail reads use cache-aside in the application service boundary. Authorization and workspace membership checks run before Redis lookup. Cached values use the existing `ProjectTemplateResponse` DTO; JPA entities and authorization decisions are not cached.

Cache keys include the configured environment and workspace ID. Mutations evict item/list keys after transaction commit, and bounded TTLs limit stale-data duration. Redis outages fall back to PostgreSQL.

## Backend module boundaries

| Module | Main responsibility |
|---|---|
| auth | Registration/login, Keycloak integration, refresh/logout and profile synchronization |
| workspace | Workspaces, memberships, invitations and workspace insights |
| project | Project and project-member records |
| projecttemplate | Project-template management |
| deliverable | Deliverables, versions, comments, decisions, activity and notifications |
| invoice | Invoices, items, payments, PDF and payment reversal |
| notification | Notification preferences |
| user | Local application profiles and administration |
| common | Security, exceptions, configuration and health |

## Important source references

- `src/main/java/com/example/delivflowbackend/common/config/SecurityConfig.java`
- `src/main/java/com/example/delivflowbackend/common/security/KeycloakUserSyncFilter.java`
- `src/main/resources/application.yaml`
- `src/main/resources/db/migration/`
- `src/main/java/com/example/delivflowbackend/*/controller/`
- `src/main/java/com/example/delivflowbackend/*/service/`
- `src/main/java/com/example/delivflowbackend/*/repository/`

Frontend source references are maintained in the frontend repository, primarily `src/routes/AppRoutes.tsx`, `src/features/` and `src/services/`.

## Architectural constraints

- Access tokens are intended to remain in frontend application memory.
- Refresh tokens are handled through an HttpOnly cookie.
- Workspace roles and project roles are separate.
- A Task Management module is not implemented.
