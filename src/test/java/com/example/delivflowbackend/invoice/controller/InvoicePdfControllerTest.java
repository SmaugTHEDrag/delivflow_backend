package com.example.delivflowbackend.invoice.controller;

import com.example.delivflowbackend.common.exception.GlobalExceptionHandler;
import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.exception.PdfGenerationException;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentHistoryResponse;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentSummaryResponse;
import com.example.delivflowbackend.invoice.dto.InvoiceResponse;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
import com.example.delivflowbackend.invoice.service.InvoicePaymentService;
import com.example.delivflowbackend.invoice.service.InvoicePdfService;
import com.example.delivflowbackend.invoice.service.InvoiceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class InvoicePdfControllerTest {
    @Mock private InvoiceService invoiceService;
    @Mock private InvoicePaymentService invoicePaymentService;
    @Mock private InvoicePdfService invoicePdfService;

    private MockMvc mockMvc;
    private UUID workspaceId;
    private UUID projectId;
    private UUID invoiceId;

    @BeforeEach
    void setUp() {
        workspaceId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        invoiceId = UUID.randomUUID();
        mockMvc = MockMvcBuilders
                .standaloneSetup(new InvoiceController(
                        invoiceService, invoicePaymentService, invoicePdfService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void downloadsIssuedInvoicePdfWithSafeHeaders() throws Exception {
        InvoiceResponse invoice = invoice(InvoiceStatus.ISSUED);
        InvoicePaymentHistoryResponse payments = new InvoicePaymentHistoryResponse(
                new InvoicePaymentSummaryResponse(
                        BigDecimal.ZERO, new BigDecimal("100.00"), InvoicePaymentStatus.UNPAID),
                List.of());
        byte[] pdf = new byte[]{0x25, 0x50, 0x44, 0x46, 0x2d};
        when(invoiceService.getInvoice(workspaceId, projectId, invoiceId)).thenReturn(invoice);
        when(invoicePaymentService.listPayments(workspaceId, projectId, invoiceId))
                .thenReturn(payments);
        when(invoicePdfService.generate(invoice, payments)).thenReturn(pdf);

        mockMvc.perform(get(
                        "/api/workspaces/{workspaceId}/projects/{projectId}/invoices/{invoiceId}/pdf",
                        workspaceId, projectId, invoiceId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(pdf))
                .andExpect(header().string(
                        "Content-Disposition",
                        "attachment; filename=\"INV-2026-000001.pdf\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void rejectsDraftInvoiceExport() throws Exception {
        when(invoiceService.getInvoice(workspaceId, projectId, invoiceId))
                .thenReturn(invoice(InvoiceStatus.DRAFT));

        mockMvc.perform(get(
                        "/api/workspaces/{workspaceId}/projects/{projectId}/invoices/{invoiceId}/pdf",
                        workspaceId, projectId, invoiceId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only issued invoices can be exported"));

        verify(invoicePaymentService, never())
                .listPayments(workspaceId, projectId, invoiceId);
        verify(invoicePdfService, never()).generate(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsCancelledInvoiceExport() throws Exception {
        when(invoiceService.getInvoice(workspaceId, projectId, invoiceId))
                .thenReturn(invoice(InvoiceStatus.VOID));

        mockMvc.perform(get(
                        "/api/workspaces/{workspaceId}/projects/{projectId}/invoices/{invoiceId}/pdf",
                        workspaceId, projectId, invoiceId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only issued invoices can be exported"));

        verify(invoicePaymentService, never())
                .listPayments(workspaceId, projectId, invoiceId);
        verify(invoicePdfService, never()).generate(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void propagatesAuthorizationFailureWithoutGeneratingPdf() throws Exception {
        when(invoiceService.getInvoice(workspaceId, projectId, invoiceId))
                .thenThrow(new ResourceNotFoundException("Invoice not found"));

        mockMvc.perform(get(
                        "/api/workspaces/{workspaceId}/projects/{projectId}/invoices/{invoiceId}/pdf",
                        workspaceId, projectId, invoiceId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Invoice not found"));

        verify(invoicePdfService, never()).generate(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void returnsGenericServerErrorWhenPdfGenerationFails() throws Exception {
        InvoiceResponse invoice = invoice(InvoiceStatus.ISSUED);
        InvoicePaymentHistoryResponse payments = new InvoicePaymentHistoryResponse(
                new InvoicePaymentSummaryResponse(
                        BigDecimal.ZERO, new BigDecimal("100.00"), InvoicePaymentStatus.UNPAID),
                List.of());
        when(invoiceService.getInvoice(workspaceId, projectId, invoiceId)).thenReturn(invoice);
        when(invoicePaymentService.listPayments(workspaceId, projectId, invoiceId))
                .thenReturn(payments);
        when(invoicePdfService.generate(invoice, payments))
                .thenThrow(new PdfGenerationException("failed", new IllegalStateException()));

        mockMvc.perform(get(
                        "/api/workspaces/{workspaceId}/projects/{projectId}/invoices/{invoiceId}/pdf",
                        workspaceId, projectId, invoiceId))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Invoice PDF could not be generated"));
    }

    private InvoiceResponse invoice(InvoiceStatus status) {
        return new InvoiceResponse(
                invoiceId,
                workspaceId,
                projectId,
                UUID.randomUUID(),
                "INV-2026-000001",
                status,
                LocalDate.of(2026, 12, 13),
                LocalDate.of(2026, 12, 20),
                "Invoice",
                "Acme Studio",
                "Website",
                "Client User",
                "client@example.com",
                UUID.randomUUID(),
                Instant.parse("2026-12-13T00:00:00Z"),
                Instant.parse("2026-12-13T00:00:00Z"),
                Instant.parse("2026-12-13T00:00:00Z"),
                null,
                null,
                List.of(),
                new BigDecimal("100.00"),
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                new BigDecimal("100.00"),
                InvoicePaymentStatus.UNPAID,
                "USD");
    }
}
