package com.example.delivflowbackend.workspace.repository;

import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import com.example.delivflowbackend.workspace.entity.WorkspaceMember;
import com.example.delivflowbackend.workspace.entity.WorkspaceMemberId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, WorkspaceMemberId> {
    Optional<WorkspaceMember> findByIdWorkspaceIdAndIdUserIdAndStatus(
            UUID workspaceId, UUID userId, MembershipStatus status);

    List<WorkspaceMember> findByIdWorkspaceIdAndStatusOrderByCreatedAtAsc(
            UUID workspaceId, MembershipStatus status);

    long countByIdWorkspaceIdAndRoleAndStatus(
            UUID workspaceId, com.example.delivflowbackend.workspace.entity.WorkspaceRole role,
            MembershipStatus status);

    boolean existsByIdWorkspaceIdAndUserEmailIgnoreCaseAndStatus(
            UUID workspaceId, String email, MembershipStatus status);
}
