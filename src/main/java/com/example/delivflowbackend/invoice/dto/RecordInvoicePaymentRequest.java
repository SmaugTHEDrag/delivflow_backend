package com.example.delivflowbackend.invoice.dto;

import com.example.delivflowbackend.invoice.entity.InvoicePaymentMethod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordInvoicePaymentRequest(
        @NotNull
        @DecimalMin(value = "0.01", inclusive = true)
        @Digits(integer = 17, fraction = 2)
        @DecimalMax(value = "99999999999999999.99", inclusive = true)
        BigDecimal amount,
        @NotNull LocalDate paymentDate,
        @NotNull InvoicePaymentMethod paymentMethod,
        @Size(max = 100) String referenceNumber,
        @Size(max = 20000) String note
) {
}
