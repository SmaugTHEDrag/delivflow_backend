package com.example.delivflowbackend.invoice.dto;

import com.example.delivflowbackend.invoice.entity.InvoicePaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InvoicePaymentResponse(
        UUID id,
        UUID invoiceId,
        BigDecimal amount,
        LocalDate paymentDate,
        InvoicePaymentMethod paymentMethod,
        String referenceNumber,
        String note,
        UUID createdByUserId,
        String createdByName,
        Instant createdAt,
        Instant reversedAt,
        UUID reversedByUserId,
        String reversedByName,
        String reversalReason
) {
}
