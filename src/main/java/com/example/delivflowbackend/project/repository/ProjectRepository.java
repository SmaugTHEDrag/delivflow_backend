package com.example.delivflowbackend.project.repository;

import com.example.delivflowbackend.project.entity.Project;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    List<Project> findByWorkspaceIdOrderByCreatedAtAsc(UUID workspaceId);

    boolean existsByWorkspace_Id(UUID workspaceId);

    @Query("""
            select p.status, count(p)
            from Project p
            where p.workspace.id = :workspaceId
            group by p.status
            """)
    List<Object[]> countByWorkspaceAndStatus(@Param("workspaceId") UUID workspaceId);

    @Query("""
            select p from Project p
            join ProjectMember pm on pm.project = p
            where p.workspace.id = :workspaceId
              and pm.user.id = :userId
              and pm.status = :status
            order by p.createdAt asc
            """)
    List<Project> findActiveAssignedProjects(
            @Param("workspaceId") UUID workspaceId,
            @Param("userId") UUID userId,
            @Param("status") MembershipStatus status);
}
