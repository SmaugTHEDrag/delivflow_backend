package com.example.delivflowbackend.invoice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AddInvoiceItemRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 2000) String description,
        @DecimalMin(value = "0.001", inclusive = true)
        @Digits(integer = 9, fraction = 3)
        @DecimalMax(value = "999999999.999", inclusive = true)
        BigDecimal quantity,
        @DecimalMin(value = "0", inclusive = true)
        @Digits(integer = 13, fraction = 2)
        @DecimalMax(value = "9999999999999.99", inclusive = true)
        BigDecimal unitPrice
) {
}
