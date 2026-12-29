package com.example.delivflowbackend.invoice.dto;

import java.util.List;

public record InvoicePaymentHistoryResponse(
        InvoicePaymentSummaryResponse summary,
        List<InvoicePaymentResponse> payments
) {
}
