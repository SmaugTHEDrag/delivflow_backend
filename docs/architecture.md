# System Architecture

## Status

**Implemented:** the repository contains a React client, Spring Boot REST API, PostgreSQL persistence and Keycloak integration.

## Components

```text
React 19 frontend
  -> Spring Boot REST API
       -> PostgreSQL
       -> Keycloak
```

- Frontend routing and protected routes are defined in the frontend repository under `src/routes/AppRoutes.tsx`.
- The backend exposes REST controllers under `src/main/java/com/example/delivflowbackend/*/controller`.
- JPA entities and repositories persist application profiles and business data.
- Flyway migrations define and evolve the PostgreSQL schema.
- Keycloak is the identity provider; PostgreSQL stores application profiles/business records, not Keycloak credentials or tokens.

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
