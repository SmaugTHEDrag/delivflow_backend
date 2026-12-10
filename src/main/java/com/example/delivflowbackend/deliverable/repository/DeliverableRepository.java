package com.example.delivflowbackend.deliverable.repository;

import com.example.delivflowbackend.deliverable.entity.Deliverable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeliverableRepository extends JpaRepository<Deliverable, UUID> {
    List<Deliverable> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
    Optional<Deliverable> findByIdAndProjectId(UUID id, UUID projectId);
}
