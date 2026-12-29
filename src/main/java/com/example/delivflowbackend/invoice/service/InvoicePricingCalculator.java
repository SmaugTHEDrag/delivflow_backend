package com.example.delivflowbackend.invoice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class InvoicePricingCalculator {
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private InvoicePricingCalculator() {
    }

    public static BigDecimal calculateLineTotal(BigDecimal quantity, BigDecimal unitPrice) {
        return quantity.multiply(unitPrice).setScale(2, ROUNDING_MODE);
    }
}
