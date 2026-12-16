package com.example.delivflowbackend.invoice.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class InvoicePricingCalculatorTest {
    @Test
    void roundsLineTotalHalfUpToTwoDecimals() {
        assertThat(InvoicePricingCalculator.calculateLineTotal(
                new BigDecimal("1.005"),
                new BigDecimal("1.00")))
                .isEqualByComparingTo("1.01");
    }

    @Test
    void supportsDecimalQuantity() {
        assertThat(InvoicePricingCalculator.calculateLineTotal(
                new BigDecimal("2.500"),
                new BigDecimal("19.99")))
                .isEqualByComparingTo("49.98");
    }
}
