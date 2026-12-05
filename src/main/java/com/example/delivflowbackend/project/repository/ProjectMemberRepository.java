package com.example.delivflowbackend.project.repository;

import com.example.delivflowbackend.project.entity.ProjectMember;
import com.example.delivflowbackend.project.entity.ProjectMemberId;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {
    List<ProjectMember> findByIdProjectIdAndStatusOrderByCreatedAtAsc(
            UUID projectId, MembershipStatus status);

    Optional<ProjectMember> findByIdProjectIdAndIdUserIdAndStatus(
            UUID projectId, UUID userId, MembershipStatus status);

    void deleteByIdProjectIdAndIdUserId(UUID projectId, UUID userId);

    @org.springframework.data.jpa.repository.Query("""
            select pm from ProjectMember pm
            join pm.project p
            where p.workspace.id = :workspaceId and pm.user.id = :userId
            """)
    List<ProjectMember> findWorkspaceProjectMemberships(
            @org.springframework.data.repository.query.Param("workspaceId") UUID workspaceId,
            @org.springframework.data.repository.query.Param("userId") UUID userId);
}
