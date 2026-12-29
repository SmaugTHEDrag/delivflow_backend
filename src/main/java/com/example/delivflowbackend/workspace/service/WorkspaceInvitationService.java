package com.example.delivflowbackend.workspace.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.workspace.dto.CreateWorkspaceInvitationRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceInvitationResponse;
import com.example.delivflowbackend.workspace.entity.*;
import com.example.delivflowbackend.workspace.invitation.email.InvitationEmailOutboxService;
import com.example.delivflowbackend.workspace.repository.WorkspaceInvitationRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkspaceInvitationService {
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final WorkspaceInvitationRepository invitationRepository;
    private final CurrentUserService currentUserService;
    private final InvitationEmailOutboxService invitationEmailOutboxService;

    @Transactional
    public WorkspaceInvitationResponse createInvitation(UUID workspaceId, CreateWorkspaceInvitationRequest request) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));
        WorkspaceMember manager = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(workspaceId, actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));
        if (manager.getRole() != WorkspaceRole.OWNER && manager.getRole() != WorkspaceRole.ADMIN) {
            throw new AccessDeniedException("Only workspace owners or administrators can invite members");
        }
        if (request.role() == WorkspaceRole.OWNER) {
            throw new IllegalArgumentException("Workspace ownership cannot be assigned through invitations");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        invitationRepository.findByWorkspaceIdAndInvitedEmailIgnoreCaseAndStatus(
                workspaceId, email, "PENDING")
                .ifPresent(invitation -> {
                    if (invitation.getExpiresAt().isAfter(Instant.now())) {
                        throw new ConflictException("A pending invitation already exists for this email");
                    }
                    invitation.setStatus("EXPIRED");
                    invitation.setRespondedAt(Instant.now());
                });

        String token = generateToken();
        WorkspaceInvitation invitation = WorkspaceInvitation.builder()
                .workspace(workspace)
                .invitedEmail(email)
                .invitedRole(request.role())
                .status("PENDING")
                .tokenHash(hash(token))
                .invitedBy(actor)
                .expiresAt(Instant.now().plusSeconds(7 * 24 * 60 * 60))
                .build();
        invitation = invitationRepository.save(invitation);
        invitationEmailOutboxService.create(workspace, invitation, token);
        return toResponse(invitation, token);
    }

    @Transactional(readOnly = true)
    public List<WorkspaceInvitationResponse> listPendingInvitations(UUID workspaceId) {
        User actor = currentUserService.getCurrentUser();
        workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspaceId, actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));
        expirePending(workspaceId);
        return invitationRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(workspaceId, "PENDING")
                .stream().map(invitation -> toResponse(invitation, null)).toList();
    }

    @Transactional
    public void cancelInvitation(UUID workspaceId, UUID invitationId) {
        User actor = currentUserService.getCurrentUser();
        WorkspaceMember manager = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(workspaceId, actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));
        if (manager.getRole() != WorkspaceRole.OWNER && manager.getRole() != WorkspaceRole.ADMIN) {
            throw new AccessDeniedException("Only workspace owners or administrators can cancel invitations");
        }
        WorkspaceInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        if (!invitation.getWorkspace().getId().equals(workspaceId)) {
            throw new AccessDeniedException("Invitation belongs to another workspace");
        }
        if (!"PENDING".equals(invitation.getStatus())) {
            throw new ConflictException("Only pending invitations can be cancelled");
        }
        invitation.setStatus("CANCELLED");
        invitation.setRespondedAt(Instant.now());
        invitationRepository.save(invitation);
    }

    @Transactional
    public WorkspaceInvitationResponse acceptInvitation(String token) {
        User actor = currentUserService.getCurrentUser();
        WorkspaceInvitation invitation = invitationRepository.findByTokenHash(hash(token))
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        if (!actor.getEmail().equalsIgnoreCase(invitation.getInvitedEmail())) {
            throw new AccessDeniedException("Invitation is for a different user");
        }
        if (!"PENDING".equals(invitation.getStatus())) {
            throw new ConflictException("Invitation is no longer pending");
        }
        if (invitation.getExpiresAt().isBefore(Instant.now())) {
            invitation.setStatus("EXPIRED");
            invitation.setRespondedAt(Instant.now());
            throw new ConflictException("Invitation has expired");
        }

        WorkspaceInvitationResponse response = toResponse(invitation, null);
        WorkspaceMemberId id = new WorkspaceMemberId(
                invitation.getWorkspace().getId(), actor.getId());
        WorkspaceMember existing = workspaceMemberRepository.findById(id).orElse(null);
        if (existing == null) {
            existing = WorkspaceMember.builder()
                    .id(id)
                    .workspace(invitation.getWorkspace())
                    .user(actor)
                    .role(invitation.getInvitedRole())
                    .status(MembershipStatus.ACTIVE)
                    .joinedAt(Instant.now())
                    .build();
        } else {
            existing.setRole(invitation.getInvitedRole());
            existing.setStatus(MembershipStatus.ACTIVE);
            existing.setJoinedAt(Instant.now());
        }
        workspaceMemberRepository.save(existing);
        invitation.setStatus("ACCEPTED");
        invitation.setAcceptedBy(actor);
        invitation.setRespondedAt(Instant.now());
        invitationRepository.save(invitation);
        return response;
    }

    @Transactional
    public void declineInvitation(String token) {
        User actor = currentUserService.getCurrentUser();
        WorkspaceInvitation invitation = invitationRepository.findByTokenHash(hash(token))
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        if (!actor.getEmail().equalsIgnoreCase(invitation.getInvitedEmail())) {
            throw new AccessDeniedException("Invitation is for a different user");
        }
        if (!"PENDING".equals(invitation.getStatus())) {
            throw new ConflictException("Invitation is no longer pending");
        }
        invitation.setStatus("DECLINED");
        invitation.setRespondedAt(Instant.now());
        invitationRepository.save(invitation);
    }

    private void expirePending(UUID workspaceId) {
        for (WorkspaceInvitation invitation :
                invitationRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(workspaceId, "PENDING")) {
            if (invitation.getExpiresAt().isBefore(Instant.now())) {
                invitation.setStatus("EXPIRED");
                invitation.setRespondedAt(Instant.now());
                invitationRepository.save(invitation);
            }
        }
    }

    private WorkspaceInvitationResponse toResponse(WorkspaceInvitation invitation, String token) {
        return new WorkspaceInvitationResponse(
                invitation.getId(),
                invitation.getInvitedEmail(),
                invitation.getInvitedRole(),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                invitation.getCreatedAt(),
                token);
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte value : digest) result.append(String.format("%02x", value));
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not secure invitation token", exception);
        }
    }
}
