package com.example.delivflowbackend.common.security;

import com.example.delivflowbackend.auth.dto.GoogleLoginExchangeRequest;
import com.example.delivflowbackend.auth.dto.KeycloakTokenResponse;
import com.example.delivflowbackend.auth.service.AuthService;
import com.example.delivflowbackend.auth.service.KeycloakAuthService;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.entity.UserStatus;
import com.example.delivflowbackend.user.repository.IUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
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
    private AuthService authService;

    @Autowired
    private IUserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private KeycloakAuthService keycloakAuthService;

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
                        .contentType(MediaType.APPLICATION_JSON)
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
    void completeGoogleLoginProvisionsMissingProfileAndHandlesReturningLoginsIdempotently() {
        long usersBefore = userRepository.count();
        String subject = "google-exchange-" + UUID.randomUUID();
        String email = "returning-" + UUID.randomUUID() + "@example.com";
        Jwt token = buildJwt(subject, email, email, "Return", "User");

        stubGoogleExchange(token);

        ResponseEntity<?> firstLogin = authService.completeGoogleLogin(
                new GoogleLoginExchangeRequest("code-1", "a".repeat(43), "nonce-value-123456"));
        assertThat(firstLogin.getStatusCode()).isEqualTo(HttpStatus.OK);
        User created = userRepository.findByKeycloakId(subject).orElseThrow();
        assertThat(created.getLastLoginAt()).isNotNull();

        UUID workspaceId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO workspaces (id, name, slug, owner_user_id) VALUES (?, ?, ?, ?)",
                workspaceId, "Returning Workspace", "ws-" + UUID.randomUUID(), created.getId());
        jdbcTemplate.update(
                "INSERT INTO workspace_members (workspace_id, user_id, role, status, joined_at) "
                        + "VALUES (?, ?, 'OWNER', 'ACTIVE', now())",
                workspaceId, created.getId());

        ResponseEntity<?> returningLogin = authService.completeGoogleLogin(
                new GoogleLoginExchangeRequest("code-2", "a".repeat(43), "nonce-value-654321"));
        assertThat(returningLogin.getStatusCode()).isEqualTo(HttpStatus.OK);

        User reloaded = userRepository.findByKeycloakId(subject).orElseThrow();
        assertThat(reloaded.getId()).isEqualTo(created.getId());
        assertThat(userRepository.count()).isEqualTo(usersBefore + 1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM workspace_members WHERE workspace_id = ? AND user_id = ?",
                Integer.class, workspaceId, created.getId())).isEqualTo(1);
    }

    @Test
    void emailConflictWithDifferentKeycloakSubjectIsRejectedWithoutMergingOrDuplicating() throws Exception {
        String existingSubject = "existing-sub-" + UUID.randomUUID();
        String conflictingSubject = "google-conflict-sub-" + UUID.randomUUID();
        String sharedEmail = "conflict-" + UUID.randomUUID() + "@example.com";

        User existing = new User();
        existing.setKeycloakId(existingSubject);
        existing.setUsername("existing_" + UUID.randomUUID().toString().substring(0, 8));
        existing.setEmail(sharedEmail);
        existing.setFirstName("Original");
        existing.setLastName("Owner");
        existing.setEmailVerified(true);
        existing.setStatus(UserStatus.ACTIVE);
        existing = userRepository.saveAndFlush(existing);
        long usersBefore = userRepository.count();

        stubGoogleExchange(buildJwt(conflictingSubject, sharedEmail, sharedEmail, "Other", "User"));

        ResponseEntity<?> exchangeResult = authService.completeGoogleLogin(
                new GoogleLoginExchangeRequest("code-conflict", "a".repeat(43), "nonce-value-123456"));
        assertThat(exchangeResult.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        mockMvc.perform(get("/api/me").with(googleJwt(conflictingSubject, sharedEmail, "Other", "User")))
                .andExpect(status().isForbidden());

        assertThat(userRepository.count()).isEqualTo(usersBefore);
        assertThat(userRepository.findByKeycloakId(conflictingSubject)).isEmpty();
        User unchanged = userRepository.findById(existing.getId()).orElseThrow();
        assertThat(unchanged.getKeycloakId()).isEqualTo(existingSubject);
        assertThat(unchanged.getFirstName()).isEqualTo("Original");
    }

    @Test
    void caseInsensitiveUsernameCollisionFallsBackCleanlyWithoutError() {
        String existingUsername = "SharedName_" + UUID.randomUUID().toString().substring(0, 8);
        User existing = new User();
        existing.setKeycloakId("existing-user-" + UUID.randomUUID());
        existing.setUsername(existingUsername);
        existing.setEmail("owner-" + UUID.randomUUID() + "@example.com");
        existing.setEmailVerified(true);
        existing.setStatus(UserStatus.ACTIVE);
        userRepository.saveAndFlush(existing);

        String googleSubject = "google-user-" + UUID.randomUUID();
        String googleEmail = "google-unique-" + UUID.randomUUID() + "@example.com";
        stubGoogleExchange(buildJwt(
                googleSubject, googleEmail, existingUsername.toLowerCase(), "Google", "User"));

        ResponseEntity<?> result = authService.completeGoogleLogin(
                new GoogleLoginExchangeRequest("code-username", "a".repeat(43), "nonce-value-123456"));

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        User provisioned = userRepository.findByKeycloakId(googleSubject).orElseThrow();
        assertThat(provisioned.getEmail()).isEqualTo(googleEmail);
        assertThat(provisioned.getUsername()).isEqualTo(googleEmail);
    }

    @Test
    void concurrentFirstTimeGoogleProvisioningSucceedsWithoutAbortedTransactionOrDuplicates() throws Exception {
        long usersBefore = userRepository.count();
        String subject = "google-concurrent-" + UUID.randomUUID();
        String email = "concurrent-" + UUID.randomUUID() + "@example.com";
        Jwt token = buildJwt(subject, email, email, "Race", "User");
        stubGoogleExchange(token);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<ResponseEntity<?>> first = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return authService.completeGoogleLogin(
                        new GoogleLoginExchangeRequest("code-a", "a".repeat(43), "nonce-value-111111"));
            });
            Future<ResponseEntity<?>> second = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return authService.completeGoogleLogin(
                        new GoogleLoginExchangeRequest("code-b", "a".repeat(43), "nonce-value-222222"));
            });

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            assertThat(first.get(15, TimeUnit.SECONDS).getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(second.get(15, TimeUnit.SECONDS).getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        assertThat(userRepository.count()).isEqualTo(usersBefore + 1);
        assertThat(userRepository.findByKeycloakId(subject)).isPresent();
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

    private void stubGoogleExchange(Jwt token) {
        when(keycloakAuthService.exchangeGoogleAuthorizationCode(anyString(), anyString(), anyString()))
                .thenReturn(new KeycloakTokenResponse(
                        token.getTokenValue(), "refresh-token", 300L, 1200L, "Bearer", "id-token"));
        when(keycloakAuthService.decodeValidatedAccessToken(token.getTokenValue()))
                .thenReturn(token);
    }

    private Jwt buildJwt(String subject, String email, String preferredUsername, String firstName, String lastName) {
        return Jwt.withTokenValue("access-" + subject)
                .header("alg", "RS256")
                .issuer("http://localhost:8180/realms/delivflow")
                .subject(subject)
                .claim("email", email)
                .claim("preferred_username", preferredUsername)
                .claim("given_name", firstName)
                .claim("family_name", lastName)
                .claim("email_verified", true)
                .build();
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
