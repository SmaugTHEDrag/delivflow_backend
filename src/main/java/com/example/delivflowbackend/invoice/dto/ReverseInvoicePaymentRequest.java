package com.example.delivflowbackend.invoice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReverseInvoicePaymentRequest(
        @NotBlank @Size(max = 20000) String reason
) {
}
