package com.example.delivflowbackend.invoice.controller;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.invoice.dto.CreateInvoiceRequest;
import com.example.delivflowbackend.invoice.dto.InvoiceResponse;
import com.example.delivflowbackend.invoice.dto.AddInvoiceItemRequest;
import com.example.delivflowbackend.invoice.dto.UpdateInvoiceItemRequest;
import com.example.delivflowbackend.invoice.dto.UpdateInvoiceRequest;
import com.example.delivflowbackend.invoice.dto.VoidInvoiceRequest;
import com.example.delivflowbackend.invoice.dto.RecordInvoicePaymentRequest;
import com.example.delivflowbackend.invoice.dto.ReverseInvoicePaymentRequest;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentHistoryResponse;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentResponse;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
import com.example.delivflowbackend.invoice.service.InvoiceService;
import com.example.delivflowbackend.invoice.service.InvoicePaymentService;
import com.example.delivflowbackend.invoice.service.InvoicePdfService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/projects/{projectId}/invoices")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class InvoiceController {
    private final InvoiceService invoiceService;
    private final InvoicePaymentService invoicePaymentService;
    private final InvoicePdfService invoicePdfService;

    @GetMapping
    public List<InvoiceResponse> list(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return invoiceService.listInvoices(workspaceId, projectId,
                page == null ? 0 : page, size == null ? 50 : size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse create(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @Valid @RequestBody CreateInvoiceRequest request) {
        return invoiceService.createDraft(workspaceId, projectId, request);
    }

    @GetMapping("/{invoiceId}")
    public InvoiceResponse get(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId) {
        return invoiceService.getInvoice(workspaceId, projectId, invoiceId);
    }

    @GetMapping("/{invoiceId}/pdf")
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId) {
        InvoiceResponse invoice = invoiceService.getInvoice(workspaceId, projectId, invoiceId);
        if (invoice.status() != InvoiceStatus.ISSUED) {
            throw new ConflictException(
                    "Only issued invoices can be exported");
        }
        var payments = invoicePaymentService.listPayments(workspaceId, projectId, invoiceId);
        byte[] pdf = invoicePdfService.generate(invoice, payments);
        String filename = safeInvoiceFilename(invoice.invoiceNumber());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(pdf);
    }

    @PatchMapping("/{invoiceId}")
    public InvoiceResponse update(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId,
            @Valid @RequestBody UpdateInvoiceRequest request) {
        return invoiceService.updateDraft(workspaceId, projectId, invoiceId, request);
    }

    @DeleteMapping("/{invoiceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId) {
        invoiceService.deleteDraft(workspaceId, projectId, invoiceId);
    }

    @PostMapping("/{invoiceId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse addItem(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId,
            @Valid @RequestBody AddInvoiceItemRequest request) {
        return invoiceService.addItem(workspaceId, projectId, invoiceId, request);
    }

    @PatchMapping("/{invoiceId}/items/{itemId}")
    public InvoiceResponse updateItem(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId, @PathVariable UUID itemId,
            @Valid @RequestBody UpdateInvoiceItemRequest request) {
        return invoiceService.updateItem(workspaceId, projectId, invoiceId, itemId, request);
    }

    @DeleteMapping("/{invoiceId}/items/{itemId}")
    public InvoiceResponse removeItem(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId, @PathVariable UUID itemId) {
        return invoiceService.removeItem(workspaceId, projectId, invoiceId, itemId);
    }

    @PostMapping("/{invoiceId}/issue")
    public InvoiceResponse issue(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId) {
        return invoiceService.issueInvoice(workspaceId, projectId, invoiceId);
    }

    @PostMapping("/{invoiceId}/void")
    public InvoiceResponse voidInvoice(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId,
            @Valid @RequestBody VoidInvoiceRequest request) {
        return invoiceService.voidInvoice(workspaceId, projectId, invoiceId, request);
    }

    @PostMapping("/{invoiceId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoicePaymentResponse recordPayment(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId,
            @Valid @RequestBody RecordInvoicePaymentRequest request) {
        return invoicePaymentService.recordPayment(workspaceId, projectId, invoiceId, request);
    }

    @GetMapping("/{invoiceId}/payments")
    public InvoicePaymentHistoryResponse listPayments(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return invoicePaymentService.listPayments(workspaceId, projectId, invoiceId,
                page == null ? 0 : page, size == null ? 50 : size);
    }

    @PostMapping("/{invoiceId}/payments/{paymentId}/reverse")
    public InvoicePaymentResponse reversePayment(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID invoiceId, @PathVariable UUID paymentId,
            @Valid @RequestBody ReverseInvoicePaymentRequest request) {
        return invoicePaymentService.reversePayment(
                workspaceId, projectId, invoiceId, paymentId, request);
    }

    private String safeInvoiceFilename(String invoiceNumber) {
        String safeNumber = invoiceNumber == null
                ? ""
                : invoiceNumber.replaceAll("[^A-Za-z0-9_-]", "-")
                        .replaceAll("-+", "-")
                        .replaceAll("^-|-$", "");
        if (safeNumber.isEmpty()) safeNumber = "invoice";
        return safeNumber + ".pdf";
    }
}
