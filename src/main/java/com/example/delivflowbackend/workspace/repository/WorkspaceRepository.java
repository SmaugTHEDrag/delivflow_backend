package com.example.delivflowbackend.workspace.repository;

import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {
    boolean existsBySlugAndArchivedAtIsNull(String slug);

    boolean existsBySlugAndArchivedAtIsNullAndIdNot(String slug, UUID id);

    @Query("""
            select w from Workspace w
            join WorkspaceMember wm on wm.workspace = w
            where wm.user.id = :userId and wm.status = :status
              and w.archivedAt is null
            order by w.createdAt asc
            """)
    List<Workspace> findActiveWorkspacesForUser(
            @Param("userId") UUID userId,
            @Param("status") MembershipStatus status);
}
