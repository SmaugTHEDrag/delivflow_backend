package com.example.delivflowbackend.invoice.repository;

import com.example.delivflowbackend.invoice.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    @Query("""
            select i from Invoice i
            where i.workspaceId = :workspaceId and i.status = :status
            """)
    List<Invoice> findByWorkspaceIdAndStatus(
            @Param("workspaceId") UUID workspaceId,
            @Param("status") com.example.delivflowbackend.invoice.entity.InvoiceStatus status);

    @EntityGraph(attributePaths = {"project", "project.workspace", "client", "createdBy", "items"})
    List<Invoice> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "project.workspace", "client", "createdBy", "items"})
    Optional<Invoice> findByIdAndProjectIdAndWorkspaceId(UUID id, UUID projectId, UUID workspaceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    @EntityGraph(attributePaths = {"items"})
    Optional<Invoice> findByIdForUpdate(@Param("id") UUID id);
}
