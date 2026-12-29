package com.example.delivflowbackend.workspace.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.entity.UserStatus;
import com.example.delivflowbackend.user.repository.IUserRepository;
import com.example.delivflowbackend.workspace.dto.CreateWorkspaceInvitationRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceInvitationResponse;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.WorkspaceInvitation;
import com.example.delivflowbackend.workspace.entity.WorkspaceMember;
import com.example.delivflowbackend.workspace.entity.WorkspaceMemberId;
import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import com.example.delivflowbackend.workspace.invitation.email.InvitationEmailOutboxRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceInvitationRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.invitation-email.encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DELIVFLOW_TEST_POSTGRES_URL", matches = "jdbc:postgresql:.*")
class WorkspaceInvitationPostgresIntegrationTest {

    @Autowired
    private WorkspaceInvitationService invitationService;
    @Autowired
    private WorkspaceRepository workspaceRepository;
    @Autowired
    private WorkspaceMemberRepository workspaceMemberRepository;
    @Autowired
    private WorkspaceInvitationRepository invitationRepository;
    @Autowired
    private InvitationEmailOutboxRepository outboxRepository;
    @Autowired
    private org.springframework.transaction.PlatformTransactionManager transactionManager;
    @Autowired
    private IUserRepository userRepository;

    @MockitoBean
    private CurrentUserService currentUserService;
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
    void expiredInvitationReplacementAndAcceptanceExpiryCommitCleanlyInPostgres() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User owner = saveUser("owner-" + suffix, "owner-" + suffix + "@example.com");
        User invitee = saveUser("invitee-" + suffix, "invitee-" + suffix + "@example.com");
        Workspace workspace = workspaceRepository.save(Workspace.builder()
                .name("PG Studio " + suffix)
                .slug("pg-studio-" + suffix)
                .owner(owner)
                .build());
        workspaceMemberRepository.save(WorkspaceMember.builder()
                .id(new WorkspaceMemberId(workspace.getId(), owner.getId()))
                .workspace(workspace)
                .user(owner)
                .role(WorkspaceRole.OWNER)
                .status(MembershipStatus.ACTIVE)
                .joinedAt(Instant.now())
                .build());

        String expiredToken = "expired-token-" + suffix;
        WorkspaceInvitation expired = invitationRepository.save(WorkspaceInvitation.builder()
                .workspace(workspace)
                .invitedEmail(invitee.getEmail())
                .invitedRole(WorkspaceRole.MEMBER)
                .status("PENDING")
                .tokenHash(sha256(expiredToken))
                .invitedBy(owner)
                .expiresAt(Instant.now().minusSeconds(60))
                .build());

        // 1. Accepting expired invitation commits EXPIRED status despite throwing ConflictException
        when(currentUserService.getCurrentUser()).thenReturn(invitee);
        assertThatThrownBy(() -> invitationService.acceptInvitation(expiredToken))
                .isInstanceOf(ConflictException.class);
        assertThat(invitationRepository.findById(expired.getId()).orElseThrow().getStatus())
                .isEqualTo("EXPIRED");

        // 2. Replacing an overdue PENDING invitation flushes EXPIRED before inserting new PENDING
        WorkspaceInvitation overdue = invitationRepository.save(WorkspaceInvitation.builder()
                .workspace(workspace)
                .invitedEmail(invitee.getEmail())
                .invitedRole(WorkspaceRole.MEMBER)
                .status("PENDING")
                .tokenHash(sha256("overdue-" + suffix))
                .invitedBy(owner)
                .expiresAt(Instant.now().minusSeconds(30))
                .build());

        when(currentUserService.getCurrentUser()).thenReturn(owner);
        WorkspaceInvitationResponse replacement = invitationService.createInvitation(
                workspace.getId(), new CreateWorkspaceInvitationRequest(invitee.getEmail(), WorkspaceRole.ADMIN));
        assertThat(replacement.status()).isEqualTo("PENDING");
        assertThat(invitationRepository.findById(overdue.getId()).orElseThrow().getStatus())
                .isEqualTo("EXPIRED");

        // 3. Verify native FOR UPDATE SKIP LOCKED outbox query executes cleanly against PostgreSQL
        var claimed = new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                .execute(status -> outboxRepository.findReadyBatch(Instant.now().plusSeconds(5), 10));
        assertThat(claimed).isNotNull();
        assertThat(claimed).anyMatch(row -> row.getInvitationId().equals(replacement.id()));
    }

    private User saveUser(String username, String email) {
        User user = new User();
        user.setKeycloakId("kc-" + username);
        user.setUsername(username);
        user.setEmail(email);
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmailVerified(true);
        user.setStatus(UserStatus.ACTIVE);
        return userRepository.save(user);
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte b : digest) {
                result.append(String.format("%02x", b));
            }
            return result.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
