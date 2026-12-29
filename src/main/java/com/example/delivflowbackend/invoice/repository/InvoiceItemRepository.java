package com.example.delivflowbackend.invoice.repository;

import com.example.delivflowbackend.invoice.entity.InvoiceItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceItemRepository extends JpaRepository<InvoiceItem, UUID> {
    List<InvoiceItem> findByInvoiceIdOrderBySortOrderAsc(UUID invoiceId);

    Optional<InvoiceItem> findByIdAndInvoiceId(UUID id, UUID invoiceId);

    @Query("select coalesce(max(i.sortOrder), -1) from InvoiceItem i where i.invoice.id = :invoiceId")
    int findMaxSortOrder(@Param("invoiceId") UUID invoiceId);
}
