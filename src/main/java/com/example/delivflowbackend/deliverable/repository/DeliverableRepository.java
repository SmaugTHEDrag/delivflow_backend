package com.example.delivflowbackend.deliverable.repository;

import com.example.delivflowbackend.deliverable.entity.Deliverable;
import com.example.delivflowbackend.deliverable.entity.DeliverableStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeliverableRepository extends JpaRepository<Deliverable, UUID> {
    List<Deliverable> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
    List<Deliverable> findByProjectIdOrderByCreatedAtDesc(UUID projectId, Pageable pageable);
    List<Deliverable> findByProjectIdAndStatusNotOrderByCreatedAtDesc(
            UUID projectId, DeliverableStatus status, Pageable pageable);
    Optional<Deliverable> findByIdAndProjectId(UUID id, UUID projectId);

    List<Deliverable> findByProjectWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
    List<Deliverable> findByProjectIdInOrderByCreatedAtDesc(Collection<UUID> projectIds);

    @Query("""
            select d.project.id, d.status, count(d)
            from Deliverable d
            where d.project.id in :projectIds
              and d.status not in :excludedStatuses
            group by d.project.id, d.status
            """)
    List<Object[]> summarizeSubmittedByProject(
            @Param("projectIds") List<UUID> projectIds,
            @Param("excludedStatuses") List<DeliverableStatus> excludedStatuses);

    @Query("""
            select d.status, count(d)
            from Deliverable d
            where d.project.workspace.id = :workspaceId
            group by d.status
            """)
    List<Object[]> countByWorkspaceAndStatus(@Param("workspaceId") UUID workspaceId);

    @Query("""
            select d.status, count(d)
            from Deliverable d
            where d.project.workspace.id = :workspaceId
              and d.status <> :excludedStatus
            group by d.status
            """)
    List<Object[]> countByWorkspaceAndStatusExcludingDraft(
            @Param("workspaceId") UUID workspaceId,
            @Param("excludedStatus") DeliverableStatus excludedStatus);

    @Query("""
            select d.status, count(d)
            from Deliverable d
            where d.project.id in :projectIds
            group by d.status
            """)
    List<Object[]> countByProjectIdInAndStatus(@Param("projectIds") Collection<UUID> projectIds);

    @Query("""
            select d.status, count(d)
            from Deliverable d
            where d.project.id in :projectIds
              and d.status <> :excludedStatus
            group by d.status
            """)
    List<Object[]> countByProjectIdInAndStatusExcludingDraft(
            @Param("projectIds") Collection<UUID> projectIds,
            @Param("excludedStatus") DeliverableStatus excludedStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Deliverable d where d.id = :id and d.project.id = :projectId")
    Optional<Deliverable> findByIdAndProjectIdForUpdate(
            @Param("id") UUID id, @Param("projectId") UUID projectId);
}
