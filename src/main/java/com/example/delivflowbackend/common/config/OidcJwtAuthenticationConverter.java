package com.example.delivflowbackend.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps an OIDC/OAuth2 access token to a Spring Security authentication.
 *
 * Default scope authorities and IdP role claims are both preserved. Roles are
 * extracted from the configured {@code app.security.jwt.role-claim-path}
 * (default {@code realm_access.roles} for Keycloak; e.g. {@code roles} for
 * Clerk, {@code https://delivflow.app/roles} for Auth0, or {@code cognito:groups}
 * for Cognito) and normalized to uppercase {@code ROLE_*} authorities so
 * {@code @PreAuthorize("hasRole('ADMIN')")} works across providers.
 *
 * Workspace/project authorization remains PostgreSQL membership-based and is
 * enforced in the service layer.
 */
@Component
public class OidcJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String ROLE_PREFIX = "ROLE_";

    private final JwtGrantedAuthoritiesConverter defaultAuthoritiesConverter =
            new JwtGrantedAuthoritiesConverter();
    private final String roleClaimPath;
    private final String principalClaim;

    public OidcJwtAuthenticationConverter(
            @Value("${app.security.jwt.role-claim-path:realm_access.roles}") String roleClaimPath,
            @Value("${app.security.jwt.principal-claim:preferred_username}") String principalClaim) {
        this.roleClaimPath = roleClaimPath;
        this.principalClaim = principalClaim;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        Collection<GrantedAuthority> defaultAuthorities = defaultAuthoritiesConverter.convert(jwt);
        if (defaultAuthorities != null) {
            authorities.addAll(defaultAuthorities);
        }
        authorities.addAll(extractRoles(jwt));

        String principalName = principalClaim != null && !principalClaim.isBlank()
                ? jwt.getClaimAsString(principalClaim)
                : null;
        if (principalName == null || principalName.isBlank()) {
            principalName = jwt.getSubject();
        }
        return new JwtAuthenticationToken(jwt, authorities, principalName);
    }

    private Collection<GrantedAuthority> extractRoles(Jwt jwt) {
        Object rawRoles = resolveClaim(jwt.getClaims(), roleClaimPath);
        if (!(rawRoles instanceof Collection<?> roles)) {
            return Set.of();
        }

        return roles.stream()
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .map(role -> role.toUpperCase(Locale.ROOT))
                .map(role -> role.startsWith(ROLE_PREFIX) ? role : ROLE_PREFIX + role)
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role))
                .collect(Collectors.toSet());
    }

    /**
     * Resolves an exact top-level claim key first (e.g. Auth0 namespaced URLs like
     * {@code https://delivflow.app/roles} or {@code cognito:groups}), then falls
     * back to dot-separated nested maps (e.g. {@code realm_access.roles}).
     */
    private Object resolveClaim(Map<String, Object> claims, String path) {
        if (claims == null || path == null || path.isBlank()) {
            return null;
        }
        if (claims.containsKey(path)) {
            return claims.get(path);
        }
        Object current = claims;
        for (String segment : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(segment);
        }
        return current;
    }
}
