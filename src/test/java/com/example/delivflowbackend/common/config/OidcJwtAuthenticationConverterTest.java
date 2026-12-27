package com.example.delivflowbackend.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class OidcJwtAuthenticationConverterTest {

    @Test
    void extractsKeycloakRealmAccessRolesAndPreservesScopes() {
        OidcJwtAuthenticationConverter converter =
                new OidcJwtAuthenticationConverter("realm_access.roles", "preferred_username");
        Jwt jwt = baseJwt()
                .claim("scope", "openid email")
                .claim("preferred_username", "alice.kc")
                .claim("realm_access", Map.of("roles", List.of("admin", "user")))
                .build();

        AbstractAuthenticationToken auth = converter.convert(jwt);

        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("alice.kc");
        assertThat(authorityNames(auth))
                .contains("SCOPE_openid", "SCOPE_email", "ROLE_ADMIN", "ROLE_USER");
    }

    @Test
    void extractsClerkFlatRolesAndUsesEmailPrincipal() {
        OidcJwtAuthenticationConverter converter =
                new OidcJwtAuthenticationConverter("roles", "email");
        Jwt jwt = baseJwt()
                .claim("email", "alice@delivflow.app")
                .claim("roles", List.of("admin", "ROLE_AUDITOR"))
                .build();

        AbstractAuthenticationToken auth = converter.convert(jwt);

        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("alice@delivflow.app");
        assertThat(authorityNames(auth))
                .contains("ROLE_ADMIN", "ROLE_AUDITOR")
                .doesNotContain("ROLE_ROLE_AUDITOR");
    }

    @Test
    void extractsAuth0NamespacedRolesClaimContainingDots() {
        OidcJwtAuthenticationConverter converter =
                new OidcJwtAuthenticationConverter("https://delivflow.app/roles", "email");
        Jwt jwt = baseJwt()
                .claim("https://delivflow.app/roles", List.of("admin"))
                .build();

        AbstractAuthenticationToken auth = converter.convert(jwt);

        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("sub-123");
        assertThat(authorityNames(auth)).contains("ROLE_ADMIN");
    }

    @Test
    void extractsCognitoGroupsClaim() {
        OidcJwtAuthenticationConverter converter =
                new OidcJwtAuthenticationConverter("cognito:groups", "cognito:username");
        Jwt jwt = baseJwt()
                .claim("cognito:username", "alice-cognito")
                .claim("cognito:groups", List.of("admin", "ops"))
                .build();

        AbstractAuthenticationToken auth = converter.convert(jwt);

        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("alice-cognito");
        assertThat(authorityNames(auth)).contains("ROLE_ADMIN", "ROLE_OPS");
    }

    private Jwt.Builder baseJwt() {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("sub-123")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
    }

    private Set<String> authorityNames(AbstractAuthenticationToken auth) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }
}
