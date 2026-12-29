package com.example.delivflowbackend.workspace.repository;

import com.example.delivflowbackend.workspace.entity.WorkspaceInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceInvitationRepository extends JpaRepository<WorkspaceInvitation, UUID> {
    List<WorkspaceInvitation> findByWorkspaceIdAndStatusOrderByCreatedAtDesc(UUID workspaceId, String status);
    Optional<WorkspaceInvitation> findByWorkspaceIdAndInvitedEmailIgnoreCaseAndStatus(
            UUID workspaceId, String invitedEmail, String status);
    Optional<WorkspaceInvitation> findByTokenHash(String tokenHash);
}
