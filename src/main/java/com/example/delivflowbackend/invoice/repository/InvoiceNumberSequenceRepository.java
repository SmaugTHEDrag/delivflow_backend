package com.example.delivflowbackend.invoice.repository;

import com.example.delivflowbackend.invoice.entity.InvoiceNumberSequence;
import com.example.delivflowbackend.invoice.entity.InvoiceNumberSequenceId;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;
import java.util.Optional;

public interface InvoiceNumberSequenceRepository
        extends JpaRepository<InvoiceNumberSequence, InvoiceNumberSequenceId> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<InvoiceNumberSequence> findById(
            @Param("id") InvoiceNumberSequenceId id);

    @Modifying
    @Query(value = """
            INSERT INTO invoice_number_sequences (workspace_id, year, last_number)
            VALUES (:workspaceId, :year, 0)
            ON CONFLICT (workspace_id, year) DO NOTHING
            """, nativeQuery = true)
    int ensureSequenceRow(@Param("workspaceId") UUID workspaceId,
                          @Param("year") int year);
}
