package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class InvoicePaymentCalculatorTest {
    @Test
    void derivesUnpaidPartialPaidAndZeroTotalStatuses() {
        assertThat(InvoicePaymentCalculator.summarize(
                InvoiceStatus.ISSUED, new BigDecimal("100.00"), BigDecimal.ZERO).paymentStatus())
                .isEqualTo(InvoicePaymentStatus.UNPAID);
        assertThat(InvoicePaymentCalculator.summarize(
                InvoiceStatus.ISSUED, new BigDecimal("100.00"), new BigDecimal("25.00"))
                .paymentStatus()).isEqualTo(InvoicePaymentStatus.PARTIALLY_PAID);
        assertThat(InvoicePaymentCalculator.summarize(
                InvoiceStatus.ISSUED, new BigDecimal("100.00"), new BigDecimal("100.00"))
                .paymentStatus()).isEqualTo(InvoicePaymentStatus.PAID);
        assertThat(InvoicePaymentCalculator.summarize(
                InvoiceStatus.ISSUED, BigDecimal.ZERO, BigDecimal.ZERO).paymentStatus())
                .isEqualTo(InvoicePaymentStatus.PAID);
    }

    @Test
    void nonIssuedInvoiceHasNoPaymentStatus() {
        assertThat(InvoicePaymentCalculator.summarize(
                InvoiceStatus.DRAFT, new BigDecimal("100.00"), BigDecimal.ZERO).paymentStatus())
                .isNull();
    }
}
