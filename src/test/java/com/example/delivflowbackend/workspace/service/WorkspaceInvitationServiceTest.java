package com.example.delivflowbackend.workspace.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.workspace.dto.CreateWorkspaceInvitationRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceInvitationResponse;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.WorkspaceInvitation;
import com.example.delivflowbackend.workspace.entity.WorkspaceMember;
import com.example.delivflowbackend.workspace.entity.WorkspaceMemberId;
import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import com.example.delivflowbackend.workspace.invitation.email.InvitationEmailOutboxService;
import com.example.delivflowbackend.workspace.repository.WorkspaceInvitationRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkspaceInvitationServiceTest {

    @Mock
    private WorkspaceRepository workspaceRepository;
    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock
    private WorkspaceInvitationRepository invitationRepository;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private InvitationEmailOutboxService invitationEmailOutboxService;

    private WorkspaceInvitationService service;

    @BeforeEach
    void setUp() {
        service = new WorkspaceInvitationService(
                workspaceRepository,
                workspaceMemberRepository,
                invitationRepository,
                currentUserService,
                invitationEmailOutboxService);
    }

    @Test
    void createInvitationRejectsArchivedWorkspace() {
        User admin = user("admin@example.com");
        Workspace archived = workspace(Instant.now().minusSeconds(60));
        when(currentUserService.getCurrentUser()).thenReturn(admin);
        when(workspaceRepository.findById(archived.getId())).thenReturn(Optional.of(archived));

        assertThatThrownBy(() -> service.createInvitation(
                archived.getId(), new CreateWorkspaceInvitationRequest("invitee@example.com", WorkspaceRole.MEMBER)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(invitationRepository, invitationEmailOutboxService);
    }

    @Test
    void listAndCancelRejectArchivedWorkspace() {
        User admin = user("admin@example.com");
        Workspace archived = workspace(Instant.now().minusSeconds(60));
        when(currentUserService.getCurrentUser()).thenReturn(admin);
        when(workspaceRepository.findById(archived.getId())).thenReturn(Optional.of(archived));

        assertThatThrownBy(() -> service.listPendingInvitations(archived.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.cancelInvitation(archived.getId(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void acceptAndDeclineRejectArchivedWorkspace() {
        User invitee = user("invitee@example.com");
        Workspace archived = workspace(Instant.now().minusSeconds(60));
        WorkspaceInvitation invitation = pendingInvitation(archived, invitee.getEmail(), WorkspaceRole.MEMBER,
                Instant.now().plusSeconds(3600));
        when(currentUserService.getCurrentUser()).thenReturn(invitee);
        when(invitationRepository.findByTokenHash(sha256("raw-token"))).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.acceptInvitation("raw-token"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("archived");
        assertThatThrownBy(() -> service.declineInvitation("raw-token"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("archived");
        verify(workspaceMemberRepository, never()).save(any());
    }

    @Test
    void createInvitationRejectsExistingActiveMemberIncludingOwner() {
        User admin = user("admin@example.com");
        Workspace ws = workspace(null);
        when(currentUserService.getCurrentUser()).thenReturn(admin);
        when(workspaceRepository.findById(ws.getId())).thenReturn(Optional.of(ws));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                ws.getId(), admin.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member(ws, admin, WorkspaceRole.ADMIN, MembershipStatus.ACTIVE)));
        when(workspaceMemberRepository.existsByIdWorkspaceIdAndUserEmailIgnoreCaseAndStatus(
                ws.getId(), "owner@example.com", MembershipStatus.ACTIVE))
                .thenReturn(true);

        assertThatThrownBy(() -> service.createInvitation(
                ws.getId(), new CreateWorkspaceInvitationRequest("owner@example.com", WorkspaceRole.MEMBER)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already an active member");
        verifyNoInteractions(invitationRepository, invitationEmailOutboxService);
    }

    @Test
    void createInvitationFlushesExpiredInvitationBeforeInsertingReplacementAndNeverExposesToken() {
        User owner = user("owner@example.com");
        Workspace ws = workspace(null);
        WorkspaceInvitation expired = pendingInvitation(
                ws, "invitee@example.com", WorkspaceRole.MEMBER, Instant.now().minusSeconds(60));
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(workspaceRepository.findById(ws.getId())).thenReturn(Optional.of(ws));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                ws.getId(), owner.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member(ws, owner, WorkspaceRole.OWNER, MembershipStatus.ACTIVE)));
        when(workspaceMemberRepository.existsByIdWorkspaceIdAndUserEmailIgnoreCaseAndStatus(
                ws.getId(), "invitee@example.com", MembershipStatus.ACTIVE))
                .thenReturn(false);
        when(invitationRepository.findByWorkspaceIdAndInvitedEmailIgnoreCaseAndStatus(
                ws.getId(), "invitee@example.com", "PENDING"))
                .thenReturn(Optional.of(expired));
        when(invitationRepository.saveAndFlush(expired)).thenReturn(expired);
        when(invitationRepository.save(any(WorkspaceInvitation.class)))
                .thenAnswer(invocation -> {
                    WorkspaceInvitation saved = invocation.getArgument(0);
                    saved.setId(UUID.randomUUID());
                    return saved;
                });

        WorkspaceInvitationResponse response = service.createInvitation(
                ws.getId(), new CreateWorkspaceInvitationRequest("invitee@example.com", WorkspaceRole.ADMIN));

        assertThat(expired.getStatus()).isEqualTo("EXPIRED");
        assertThat(expired.getRespondedAt()).isNotNull();
        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.email()).isEqualTo("invitee@example.com");
        assertThat(response.role()).isEqualTo(WorkspaceRole.ADMIN);
        assertThat(Arrays.stream(WorkspaceInvitationResponse.class.getRecordComponents())
                .map(c -> c.getName()))
                .doesNotContain("invitationToken");

        InOrder order = inOrder(invitationRepository, invitationEmailOutboxService);
        order.verify(invitationRepository).saveAndFlush(expired);
        order.verify(invitationRepository).save(any(WorkspaceInvitation.class));
        ArgumentCaptor<String> rawTokenCaptor = ArgumentCaptor.forClass(String.class);
        order.verify(invitationEmailOutboxService)
                .create(eq(ws), any(WorkspaceInvitation.class), rawTokenCaptor.capture());
        assertThat(rawTokenCaptor.getValue()).isNotBlank();
    }

    @Test
    void acceptInvitationReturnsPersistedAcceptedStatusForNewMember() {
        User invitee = user("invitee@example.com");
        Workspace ws = workspace(null);
        WorkspaceInvitation invitation = pendingInvitation(
                ws, invitee.getEmail(), WorkspaceRole.MEMBER, Instant.now().plusSeconds(3600));
        when(currentUserService.getCurrentUser()).thenReturn(invitee);
        when(invitationRepository.findByTokenHash(sha256("valid-token"))).thenReturn(Optional.of(invitation));
        when(workspaceMemberRepository.findById(new WorkspaceMemberId(ws.getId(), invitee.getId())))
                .thenReturn(Optional.empty());
        when(invitationRepository.save(invitation)).thenReturn(invitation);

        WorkspaceInvitationResponse response = service.acceptInvitation("valid-token");

        assertThat(response.status()).isEqualTo("ACCEPTED");
        assertThat(invitation.getStatus()).isEqualTo("ACCEPTED");
        assertThat(invitation.getAcceptedBy()).isEqualTo(invitee);
        assertThat(invitation.getRespondedAt()).isNotNull();
        verify(workspaceMemberRepository).save(any(WorkspaceMember.class));
    }

    @Test
    void acceptInvitationPreventsDemotingExistingOwner() {
        User owner = user("owner@example.com");
        Workspace ws = workspace(null);
        WorkspaceInvitation invitation = pendingInvitation(
                ws, owner.getEmail(), WorkspaceRole.MEMBER, Instant.now().plusSeconds(3600));
        WorkspaceMember ownerMembership = member(ws, owner, WorkspaceRole.OWNER, MembershipStatus.ACTIVE);
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(invitationRepository.findByTokenHash(sha256("owner-token"))).thenReturn(Optional.of(invitation));
        when(workspaceMemberRepository.findById(new WorkspaceMemberId(ws.getId(), owner.getId())))
                .thenReturn(Optional.of(ownerMembership));

        assertThatThrownBy(() -> service.acceptInvitation("owner-token"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("owners cannot be modified");
        assertThat(ownerMembership.getRole()).isEqualTo(WorkspaceRole.OWNER);
        verify(workspaceMemberRepository, never()).save(any());
        verify(invitationRepository, never()).save(any());
    }

    @Test
    void acceptInvitationPersistsExpiredStatusAndDoesNotRollbackConflictException() throws Exception {
        User invitee = user("invitee@example.com");
        Workspace ws = workspace(null);
        WorkspaceInvitation expired = pendingInvitation(
                ws, invitee.getEmail(), WorkspaceRole.MEMBER, Instant.now().minusSeconds(120));
        when(currentUserService.getCurrentUser()).thenReturn(invitee);
        when(invitationRepository.findByTokenHash(sha256("expired-token"))).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.acceptInvitation("expired-token"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("expired");
        assertThat(expired.getStatus()).isEqualTo("EXPIRED");
        assertThat(expired.getRespondedAt()).isNotNull();
        verify(invitationRepository).save(expired);

        Method acceptMethod = WorkspaceInvitationService.class.getMethod("acceptInvitation", String.class);
        Transactional tx = acceptMethod.getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.noRollbackFor()).contains(ConflictException.class);
    }

    @Test
    void declineInvitationPersistsExpiredStatusWhenPastExpiry() throws Exception {
        User invitee = user("invitee@example.com");
        Workspace ws = workspace(null);
        WorkspaceInvitation expired = pendingInvitation(
                ws, invitee.getEmail(), WorkspaceRole.MEMBER, Instant.now().minusSeconds(120));
        when(currentUserService.getCurrentUser()).thenReturn(invitee);
        when(invitationRepository.findByTokenHash(sha256("expired-token"))).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.declineInvitation("expired-token"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("expired");
        assertThat(expired.getStatus()).isEqualTo("EXPIRED");
        verify(invitationRepository).save(expired);

        Method declineMethod = WorkspaceInvitationService.class.getMethod("declineInvitation", String.class);
        Transactional tx = declineMethod.getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.noRollbackFor()).contains(ConflictException.class);
    }

    @Test
    void listPendingInvitationsRestrictsToOwnerOrAdminAndUsesReadWriteTransaction() throws Exception {
        User regularMember = user("member@example.com");
        Workspace ws = workspace(null);
        when(currentUserService.getCurrentUser()).thenReturn(regularMember);
        when(workspaceRepository.findById(ws.getId())).thenReturn(Optional.of(ws));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                ws.getId(), regularMember.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member(ws, regularMember, WorkspaceRole.MEMBER, MembershipStatus.ACTIVE)));

        assertThatThrownBy(() -> service.listPendingInvitations(ws.getId()))
                .isInstanceOf(AccessDeniedException.class);

        Method listMethod = WorkspaceInvitationService.class.getMethod("listPendingInvitations", UUID.class);
        Transactional tx = listMethod.getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.readOnly()).isFalse();
    }

    @Test
    void listPendingInvitationsExpiresOverdueInvitationsForAdmin() {
        User admin = user("admin@example.com");
        Workspace ws = workspace(null);
        WorkspaceInvitation expired = pendingInvitation(
                ws, "old@example.com", WorkspaceRole.MEMBER, Instant.now().minusSeconds(10));
        WorkspaceInvitation active = pendingInvitation(
                ws, "fresh@example.com", WorkspaceRole.MEMBER, Instant.now().plusSeconds(3600));
        when(currentUserService.getCurrentUser()).thenReturn(admin);
        when(workspaceRepository.findById(ws.getId())).thenReturn(Optional.of(ws));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                ws.getId(), admin.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member(ws, admin, WorkspaceRole.ADMIN, MembershipStatus.ACTIVE)));
        when(invitationRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(ws.getId(), "PENDING"))
                .thenReturn(List.of(expired, active))
                .thenReturn(List.of(active));

        List<WorkspaceInvitationResponse> result = service.listPendingInvitations(ws.getId());

        assertThat(expired.getStatus()).isEqualTo("EXPIRED");
        verify(invitationRepository).save(expired);
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().email()).isEqualTo("fresh@example.com");
    }

    private static User user(String email) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setUsername(email.substring(0, email.indexOf('@')));
        return user;
    }

    private static Workspace workspace(Instant archivedAt) {
        Workspace ws = new Workspace();
        ws.setId(UUID.randomUUID());
        ws.setName("Studio");
        ws.setSlug("studio");
        ws.setArchivedAt(archivedAt);
        return ws;
    }

    private static WorkspaceMember member(Workspace ws, User user, WorkspaceRole role, MembershipStatus status) {
        return WorkspaceMember.builder()
                .id(new WorkspaceMemberId(ws.getId(), user.getId()))
                .workspace(ws)
                .user(user)
                .role(role)
                .status(status)
                .build();
    }

    private static WorkspaceInvitation pendingInvitation(
            Workspace ws, String email, WorkspaceRole role, Instant expiresAt) {
        return WorkspaceInvitation.builder()
                .id(UUID.randomUUID())
                .workspace(ws)
                .invitedEmail(email)
                .invitedRole(role)
                .status("PENDING")
                .tokenHash("hash")
                .expiresAt(expiresAt)
                .build();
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
