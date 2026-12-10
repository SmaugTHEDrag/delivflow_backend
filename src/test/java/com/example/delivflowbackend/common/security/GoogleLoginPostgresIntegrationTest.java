package com.example.delivflowbackend.common.security;

import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.repository.IUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DELIVFLOW_TEST_POSTGRES_URL", matches = "jdbc:postgresql:.*")
class GoogleLoginPostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IUserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
    }

    @Test
    void firstAndRepeatedGoogleLoginsPersistOneProfileAndPreserveWorkspaceData() throws Exception {
        long usersBeforeLogin = userRepository.count();
        String subject = "google-sub-" + UUID.randomUUID();
        String email = "google-" + UUID.randomUUID() + "@example.com";

        mockMvc.perform(get("/api/me").with(googleJwt(subject, email, "Google", "User")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value(subject))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.firstName").value("Google"))
                .andExpect(jsonPath("$.lastName").value("User"));

        User persisted = userRepository.findByKeycloakId(subject).orElseThrow();
        assertThat(persisted.getEmail()).isEqualTo(email);
        assertThat(persisted.getUsername()).isEqualTo(email);
        assertThat(persisted.getEmailVerified()).isTrue();
        assertThat(userRepository.count()).isEqualTo(usersBeforeLogin + 1);

        UUID workspaceId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO workspaces (id, name, slug, owner_user_id) VALUES (?, ?, ?, ?)",
                workspaceId,
                "Google user's workspace",
                "google-" + UUID.randomUUID(),
                persisted.getId());
        jdbcTemplate.update(
                "INSERT INTO workspace_members (workspace_id, user_id, role, status, joined_at) "
                        + "VALUES (?, ?, 'OWNER', 'ACTIVE', now())",
                workspaceId,
                persisted.getId());

        mockMvc.perform(get("/api/me").with(googleJwt(subject, email, "Changed", "Claims")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value(subject))
                .andExpect(jsonPath("$.firstName").value("Google"))
                .andExpect(jsonPath("$.lastName").value("User"));

        mockMvc.perform(patch("/api/me")
                        .with(googleJwt(subject, email, "Changed", "Claims"))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Profile\",\"lastName\":\"Owner\","
                                + "\"avatarUrl\":\"https://example.com/avatar.png\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Profile"))
                .andExpect(jsonPath("$.lastName").value("Owner"))
                .andExpect(jsonPath("$.avatarUrl").value("https://example.com/avatar.png"));

        User updated = userRepository.findByKeycloakId(subject).orElseThrow();
        assertThat(updated.getFirstName()).isEqualTo("Profile");
        assertThat(updated.getLastName()).isEqualTo("Owner");
        assertThat(updated.getAvatarUrl()).isEqualTo("https://example.com/avatar.png");

        assertThat(userRepository.findByKeycloakId(subject).orElseThrow().getId())
                .isEqualTo(persisted.getId());
        assertThat(userRepository.count()).isEqualTo(usersBeforeLogin + 1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM workspace_members WHERE workspace_id = ? AND user_id = ?",
                Integer.class,
                workspaceId,
                persisted.getId())).isEqualTo(1);
    }

    @Test
    void unverifiedOrMissingIdentityClaimsAreNotPersisted() throws Exception {
        String unverifiedSubject = "google-sub-" + UUID.randomUUID();
        String unverifiedEmail = "google-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(get("/api/me").with(googleJwt(unverifiedSubject, unverifiedEmail, "Test", "User", false)))
                .andExpect(status().isForbidden());
        assertThat(userRepository.findByKeycloakId(unverifiedSubject)).isEmpty();

        String missingVerificationSubject = "google-sub-" + UUID.randomUUID();
        mockMvc.perform(get("/api/me").with(jwt().jwt(token -> token
                        .subject(missingVerificationSubject)
                        .claim("email", "google-" + UUID.randomUUID() + "@example.com"))))
                .andExpect(status().isForbidden());
        assertThat(userRepository.findByKeycloakId(missingVerificationSubject)).isEmpty();

        String missingEmailSubject = "google-sub-" + UUID.randomUUID();
        mockMvc.perform(get("/api/me").with(jwt().jwt(token -> token
                        .subject(missingEmailSubject)
                        .claim("email_verified", true))))
                .andExpect(status().isForbidden());
        assertThat(userRepository.findByKeycloakId(missingEmailSubject)).isEmpty();
    }

    private RequestPostProcessor googleJwt(
            String subject, String email, String firstName, String lastName) {
        return googleJwt(subject, email, firstName, lastName, true);
    }

    private RequestPostProcessor googleJwt(
            String subject, String email, String firstName, String lastName, boolean emailVerified) {
        return jwt().jwt(token -> token
                .subject(subject)
                .claim("email", email)
                .claim("preferred_username", email)
                .claim("given_name", firstName)
                .claim("family_name", lastName)
                .claim("email_verified", emailVerified));
    }
}
