package com.example.delivflowbackend.deliverable.repository;

import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, UUID> {
    @EntityGraph(attributePaths = "user")
    List<ActivityLog> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    @EntityGraph(attributePaths = "user")
    List<ActivityLog> findByProjectIdOrderByCreatedAtDesc(UUID projectId, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    List<ActivityLog> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    List<ActivityLog> findByWorkspaceIdAndProjectIdInOrderByCreatedAtDesc(
            UUID workspaceId, Collection<UUID> projectIds, Pageable pageable);
}
