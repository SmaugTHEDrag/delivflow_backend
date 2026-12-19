package com.example.delivflowbackend.workspace.dto;

import java.math.BigDecimal;
import java.util.List;

public record WorkspaceFinancialInsightsResponse(
        BigDecimal totalInvoiced,
        BigDecimal totalPaid,
        BigDecimal outstandingBalance,
        long unpaidInvoiceCount,
        long partiallyPaidInvoiceCount,
        long paidInvoiceCount,
        long overdueInvoiceCount,
        String currencyCode,
        boolean mixedCurrencies,
        List<String> excludedCurrencyCodes
) {
}
