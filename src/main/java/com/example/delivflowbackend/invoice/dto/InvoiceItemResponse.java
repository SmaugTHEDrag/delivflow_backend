package com.example.delivflowbackend.invoice.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InvoiceItemResponse(
        UUID id,
        String name,
        String description,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        Integer sortOrder,
        Instant createdAt,
        Instant updatedAt
) {
}
