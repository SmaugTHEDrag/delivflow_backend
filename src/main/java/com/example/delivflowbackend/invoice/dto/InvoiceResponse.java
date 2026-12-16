package com.example.delivflowbackend.invoice.dto;

import com.example.delivflowbackend.invoice.entity.InvoiceStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.math.BigDecimal;
import java.util.UUID;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;

public record InvoiceResponse(
        UUID id,
        UUID workspaceId,
        UUID projectId,
        UUID clientUserId,
        String invoiceNumber,
        InvoiceStatus status,
        LocalDate issueDate,
        LocalDate dueDate,
        String description,
        String workspaceName,
        String projectName,
        String clientName,
        String clientEmail,
        UUID createdByUserId,
        Instant createdAt,
        Instant updatedAt,
        Instant issuedAt,
        Instant voidedAt,
        String voidReason,
        List<InvoiceItemResponse> items,
        BigDecimal subtotal,
        BigDecimal total,
        BigDecimal amountPaid,
        BigDecimal outstandingBalance,
        InvoicePaymentStatus paymentStatus,
        String currencyCode
) {
}
