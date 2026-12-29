package com.example.delivflowbackend.invoice.repository;

import com.example.delivflowbackend.invoice.entity.InvoicePayment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoicePaymentRepository extends JpaRepository<InvoicePayment, UUID> {
    interface InvoicePaymentTotal {
        UUID getInvoiceId();
        BigDecimal getAmountPaid();
    }

    List<InvoicePayment> findByInvoiceIdOrderByPaymentDateDescCreatedAtDesc(UUID invoiceId);
    List<InvoicePayment> findByInvoiceIdOrderByPaymentDateDescCreatedAtDesc(UUID invoiceId, Pageable pageable);
    List<InvoicePayment> findByInvoiceIdAndReversedAtIsNullOrderByPaymentDateDescCreatedAtDesc(
            UUID invoiceId, Pageable pageable);

    @Query("""
            select coalesce(sum(p.amount), 0)
            from InvoicePayment p
            where p.invoice.id = :invoiceId and p.reversedAt is null
            """)
    BigDecimal sumActiveByInvoiceId(@Param("invoiceId") UUID invoiceId);

    @Query("""
            select p.invoice.id as invoiceId, sum(p.amount) as amountPaid
            from InvoicePayment p
            where p.invoice.id in :invoiceIds and p.reversedAt is null
            group by p.invoice.id
            """)
    List<InvoicePaymentTotal> sumActiveByInvoiceIds(@Param("invoiceIds") List<UUID> invoiceIds);

    @Query("""
            select count(p)
            from InvoicePayment p
            where p.invoice.id = :invoiceId and p.reversedAt is null
            """)
    long countActiveByInvoiceId(@Param("invoiceId") UUID invoiceId);

    Optional<InvoicePayment> findByIdAndInvoiceId(UUID id, UUID invoiceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from InvoicePayment p where p.id = :id and p.invoice.id = :invoiceId")
    Optional<InvoicePayment> findByIdAndInvoiceIdForUpdate(
            @Param("id") UUID id, @Param("invoiceId") UUID invoiceId);
}
