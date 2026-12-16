package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.invoice.dto.InvoicePaymentSummaryResponse;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class InvoicePaymentCalculator {
    private InvoicePaymentCalculator() {
    }

    public static InvoicePaymentSummaryResponse summarize(
            InvoiceStatus invoiceStatus, BigDecimal invoiceTotal, BigDecimal amountPaid) {
        BigDecimal total = normalize(invoiceTotal);
        BigDecimal paid = normalize(amountPaid);
        BigDecimal outstanding = total.subtract(paid).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        InvoicePaymentStatus status;
        if (invoiceStatus != InvoiceStatus.ISSUED) {
            status = null;
        } else if (total.compareTo(BigDecimal.ZERO) == 0
                || paid.compareTo(total) >= 0) {
            status = InvoicePaymentStatus.PAID;
        } else if (paid.compareTo(BigDecimal.ZERO) == 0) {
            status = InvoicePaymentStatus.UNPAID;
        } else {
            status = InvoicePaymentStatus.PARTIALLY_PAID;
        }
        return new InvoicePaymentSummaryResponse(paid, outstanding, status);
    }

    private static BigDecimal normalize(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
