# Environment Configuration

This document lists variable categories and names. Never record real secrets.

## Backend

| Category | Examples |
|---|---|
| Database | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` |
| Keycloak | `KEYCLOAK_BASE_URL`, `KEYCLOAK_REALM`, `KEYCLOAK_ISSUER_URI` |
| Backend client | `KEYCLOAK_BACKEND_CLIENT_ID`, `KEYCLOAK_BACKEND_CLIENT_SECRET` |
| JWT | `KEYCLOAK_EXPECTED_AUDIENCES` |
| CORS | `CORS_ALLOWED_ORIGINS` |
| Refresh cookie | `AUTH_REFRESH_COOKIE_SECURE`, `AUTH_REFRESH_COOKIE_SAME_SITE` |
| Email verification | `KEYCLOAK_EMAIL_VERIFICATION_CLIENT_ID`, redirect URI, lifespan, reconciliation interval |
| Google login | `KEYCLOAK_GOOGLE_LOGIN_REDIRECT_URI` |

## Frontend

Frontend Vite variables include:

- `VITE_API_BASE_URL`
- `VITE_KEYCLOAK_URL`
- `VITE_KEYCLOAK_REALM`
- `VITE_KEYCLOAK_CLIENT_ID`
- `VITE_KEYCLOAK_GOOGLE_IDP_ALIAS`
- `VITE_KEYCLOAK_REDIRECT_URI`

## PostgreSQL test profile

The isolated PostgreSQL harness uses:

- `DELIVFLOW_TEST_POSTGRES_URL`
- `DELIVFLOW_TEST_POSTGRES_USERNAME`
- `DELIVFLOW_TEST_POSTGRES_PASSWORD`

## Source references

- `src/main/resources/application.yaml`
- frontend `.env.example`
- `docker-compose.yml`
- Any dedicated Phase 11 test/runtime Compose files, if added in a later implementation, must be reviewed separately; none are present in the current backend checkout.

Configuration examples are defaults where shown; deployment values must be set explicitly and secrets must remain outside documentation/source control.
