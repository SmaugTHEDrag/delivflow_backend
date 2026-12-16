package com.example.delivflowbackend.invoice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record CreateInvoiceRequest(
        @NotNull UUID clientUserId,
        LocalDate dueDate,
        @Size(max = 20000) String description
) {
}
