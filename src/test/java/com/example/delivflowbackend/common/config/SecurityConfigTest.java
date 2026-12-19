package com.example.delivflowbackend.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityConfigTest {

    @Test
    void jwtDecoderFailsClosedWhenAudiencesAreMissing() {
        SecurityConfig config = new SecurityConfig(null, null);

        assertThatThrownBy(() ->
                config.jwtDecoder("http://localhost:8180/realms/delivflow", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.security.jwt.audiences");
    }

    @Test
    void audienceValidatorAcceptsConfiguredAudience() {
        OAuth2TokenValidator<Jwt> validator = SecurityConfig.audienceValidator(List.of("delivflow-backend"));
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .audience(List.of("delivflow-backend"))
                .subject("subject")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        OAuth2TokenValidatorResult result = validator.validate(jwt);

        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void audienceValidatorRejectsMissingOrUnexpectedAudience() {
        OAuth2TokenValidator<Jwt> validator = SecurityConfig.audienceValidator(List.of("delivflow-backend"));
        Jwt missingAudience = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("subject")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        Jwt unexpectedAudience = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .audience(List.of("another-client"))
                .subject("subject")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        assertThat(validator.validate(missingAudience).hasErrors()).isTrue();
        assertThat(validator.validate(unexpectedAudience).hasErrors()).isTrue();
    }

    @Test
    void issuerValidatorRejectsUnexpectedIssuer() {
        OAuth2TokenValidator<Jwt> validator =
                JwtValidators.createDefaultWithIssuer("http://localhost:8180/realms/delivflow");
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuer("http://localhost:8180/realms/other")
                .subject("subject")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        assertThat(validator.validate(jwt).hasErrors()).isTrue();
    }
}
