package com.example.delivflowbackend.deliverable.repository;

import com.example.delivflowbackend.deliverable.entity.Deliverable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeliverableRepository extends JpaRepository<Deliverable, UUID> {
    List<Deliverable> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
    Optional<Deliverable> findByIdAndProjectId(UUID id, UUID projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Deliverable d where d.id = :id and d.project.id = :projectId")
    Optional<Deliverable> findByIdAndProjectIdForUpdate(
            @Param("id") UUID id, @Param("projectId") UUID projectId);
}
