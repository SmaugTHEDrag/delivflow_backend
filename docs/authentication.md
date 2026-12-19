# Authentication

## Status

**Implemented:** stateless JWT resource-server authentication and Keycloak integration are present. **Not fully verified:** production TLS, proxy, Keycloak runtime and complete end-to-end deployment behavior.

## Identity model

Keycloak is the identity provider and owns credentials, login sessions and token issuance. PostgreSQL stores application profiles keyed by Keycloak identity, not passwords or refresh/access tokens.

## JWT validation

`src/main/java/com/example/delivflowbackend/common/config/SecurityConfig.java` configures issuer and audience validation. Missing configured audiences fail closed; issuer and audience validators are applied to the Nimbus JWT decoder.

## Protected API access

Protected APIs receive a Bearer access token. The resource server maps Keycloak roles and the Keycloak user-sync filter establishes or synchronizes the local application profile.

## Refresh and logout

The refresh and logout endpoints use cookie-authenticated refresh-token behavior. Refresh/logout require CSRF protection in the configured cookie-authenticated mutation matcher. The refresh cookie is HttpOnly and configured for Secure/SameSite values. Access tokens should remain in frontend application memory.

## Important source references

- `src/main/java/com/example/delivflowbackend/auth/controller/AuthController.java`
- `src/main/java/com/example/delivflowbackend/auth/service/AuthService.java`
- `src/main/java/com/example/delivflowbackend/auth/service/KeycloakAuthService.java`
- `src/main/java/com/example/delivflowbackend/auth/service/RefreshTokenCookieService.java`
- `src/main/java/com/example/delivflowbackend/common/config/SecurityConfig.java`
- `src/main/java/com/example/delivflowbackend/common/config/KeycloakJwtAuthenticationConverter.java`
- `src/main/java/com/example/delivflowbackend/common/security/KeycloakUserSyncFilter.java`
- `../AUTHENTICATION.md`
- [Keycloak email verification](keycloak-email-verification.md)

## Known limitations

- Production TLS, reverse-proxy and deployed-cookie behavior require runtime verification.
- Phase 11 remains PARTIALLY COMPLETED / BLOCKED.
- Keycloak theme/runtime compatibility and realm/client configuration must be verified against the target environment.
