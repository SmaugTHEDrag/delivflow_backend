package com.example.delivflowbackend.invoice.dto;

import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;

import java.math.BigDecimal;

public record InvoicePaymentSummaryResponse(
        BigDecimal amountPaid,
        BigDecimal outstandingBalance,
        InvoicePaymentStatus paymentStatus
) {
}
