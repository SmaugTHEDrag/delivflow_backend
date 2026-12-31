package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.invoice.dto.*;
import com.example.delivflowbackend.invoice.entity.*;
import com.example.delivflowbackend.invoice.repository.InvoicePaymentRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceRepository;
import com.example.delivflowbackend.project.entity.Project;
import com.example.delivflowbackend.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InvoicePaymentService {
    private final InvoiceRepository invoiceRepository;
    private final InvoicePaymentRepository invoicePaymentRepository;
    private final ActivityLogRepository activityLogRepository;
    private final CurrentUserService currentUserService;
    private final InvoiceService invoiceService;

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 100;

    @Transactional(readOnly = true)
    public InvoicePaymentHistoryResponse listPayments(UUID workspaceId, UUID projectId, UUID invoiceId) {
        return listPayments(workspaceId, projectId, invoiceId, null, null);
    }

    @Transactional(readOnly = true)
    public InvoicePaymentHistoryResponse listPayments(
            UUID workspaceId, UUID projectId, UUID invoiceId, Integer page, Integer size) {
        User actor = currentUserService.getCurrentUser();
        Project project = invoiceService.requireInvoiceProjectContext(workspaceId, projectId);
        Invoice invoice = invoiceService.findInvoice(workspaceId, projectId, invoiceId);
        invoiceService.requireInvoiceViewAccess(project, actor, invoice);

        boolean clientView = invoiceService.isClientInvoiceViewer(project, actor);
        List<InvoicePayment> rawPayments;
        if (page == null && size == null) {
            rawPayments = invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateDescCreatedAtDesc(invoiceId);
        } else {
            var pageRequest = org.springframework.data.domain.PageRequest.of(
                    page == null || page < 0 ? 0 : page,
                    size == null || size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE));
            rawPayments = clientView
                    ? invoicePaymentRepository.findByInvoiceIdAndReversedAtIsNullOrderByPaymentDateDescCreatedAtDesc(
                            invoiceId, pageRequest)
                    : invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateDescCreatedAtDesc(
                            invoiceId, pageRequest);
        }
        List<InvoicePaymentResponse> payments = rawPayments.stream()
                .filter(payment -> !clientView || payment.getReversedAt() == null)
                .map(payment -> toResponse(payment, !clientView))
                .toList();
        return new InvoicePaymentHistoryResponse(summary(invoice), payments);
    }

    @Transactional
    public InvoicePaymentResponse recordPayment(UUID workspaceId, UUID projectId, UUID invoiceId,
                                                RecordInvoicePaymentRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = invoiceService.requireProjectAccess(workspaceId, projectId, actor);
        invoiceService.requireInvoiceManager(project, actor);
        invoiceService.requireActiveProject(project);

        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .filter(item -> item.getProject().getId().equals(projectId)
                        && item.getWorkspaceId() != null
                        && item.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (invoice.getStatus() != InvoiceStatus.ISSUED) {
            throw new ConflictException("Payments can only be recorded for issued invoices");
        }

        validatePaymentAmount(request);
        BigDecimal invoiceTotal = normalizeMoney(invoice.getTotal());
        if (invoiceTotal.compareTo(BigDecimal.ZERO) == 0) {
            throw new ConflictException("Payments cannot be recorded for a zero-total invoice");
        }

        BigDecimal amountPaid = normalizeMoney(invoicePaymentRepository.sumActiveByInvoiceId(invoiceId));
        BigDecimal outstanding = invoiceTotal.subtract(amountPaid).setScale(2, RoundingMode.HALF_UP);
        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ConflictException("The invoice is already paid");
        }
        if (request.amount().compareTo(outstanding) > 0) {
            throw new IllegalArgumentException("Payment amount exceeds the outstanding balance");
        }

        InvoicePayment payment = InvoicePayment.builder()
                .invoice(invoice)
                .amount(request.amount().setScale(2, RoundingMode.HALF_UP))
                .paymentDate(request.paymentDate())
                .paymentMethod(request.paymentMethod())
                .referenceNumber(normalizeOptional(request.referenceNumber()))
                .note(normalizeOptional(request.note()))
                .createdBy(actor)
                .build();
        payment = invoicePaymentRepository.saveAndFlush(payment);
        recordActivity(actor, project, "PAYMENT_RECORDED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\",\"paymentId\":\"" + payment.getId()
                        + "\",\"amount\":\"" + payment.getAmount().toPlainString()
                        + "\",\"paymentMethod\":\"" + payment.getPaymentMethod() + "\"}");
        return toResponse(payment, true);
    }

    @Transactional
    public InvoicePaymentResponse reversePayment(UUID workspaceId, UUID projectId, UUID invoiceId,
                                                 UUID paymentId, ReverseInvoicePaymentRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = invoiceService.requireProjectAccess(workspaceId, projectId, actor);
        invoiceService.requireInvoiceManager(project, actor);
        invoiceService.requireActiveProject(project);

        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .filter(item -> item.getProject().getId().equals(projectId)
                        && item.getWorkspaceId() != null
                        && item.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (invoice.getStatus() != InvoiceStatus.ISSUED) {
            throw new ConflictException("Only payments on issued invoices can be reversed");
        }

        InvoicePayment payment = invoicePaymentRepository
                .findByIdAndInvoiceIdForUpdate(paymentId, invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        if (payment.getReversedAt() != null) {
            throw new ConflictException("Payment has already been reversed");
        }
        String reason = request.reason().trim();
        payment.setReversedAt(Instant.now());
        payment.setReversedBy(actor);
        payment.setReversalReason(reason);
        payment = invoicePaymentRepository.saveAndFlush(payment);
        recordActivity(actor, project, "PAYMENT_REVERSED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\",\"paymentId\":\"" + payment.getId()
                        + "\",\"amount\":\"" + payment.getAmount().toPlainString()
                        + "\",\"paymentMethod\":\"" + payment.getPaymentMethod() + "\"}");
        return toResponse(payment, true);
    }

    public InvoicePaymentSummaryResponse summary(Invoice invoice) {
        return InvoicePaymentCalculator.summarize(
                invoice.getStatus(), invoice.getTotal(),
                invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()));
    }

    private void validatePaymentAmount(RecordInvoicePaymentRequest request) {
        if (request.amount() == null
                || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero");
        }
        if (request.amount().scale() > 2
                || request.amount().precision() - request.amount().scale() > 17) {
            throw new IllegalArgumentException("Payment amount exceeds the supported precision");
        }
    }

    private BigDecimal normalizeMoney(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private String normalizeOptional(String value) {
        if (value == null) return null;
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private InvoicePaymentResponse toResponse(InvoicePayment payment, boolean includeInternalDetails) {
        return new InvoicePaymentResponse(
                payment.getId(),
                payment.getInvoice().getId(),
                payment.getAmount().setScale(2, RoundingMode.HALF_UP),
                payment.getPaymentDate(),
                payment.getPaymentMethod(),
                payment.getReferenceNumber(),
                includeInternalDetails ? payment.getNote() : null,
                includeInternalDetails ? payment.getCreatedBy().getId() : null,
                includeInternalDetails ? displayName(payment.getCreatedBy()) : null,
                includeInternalDetails ? payment.getCreatedAt() : null,
                includeInternalDetails ? payment.getReversedAt() : null,
                includeInternalDetails && payment.getReversedBy() != null
                        ? payment.getReversedBy().getId() : null,
                includeInternalDetails && payment.getReversedBy() != null
                        ? displayName(payment.getReversedBy()) : null,
                includeInternalDetails ? payment.getReversalReason() : null);
    }

    private String displayName(User user) {
        String fullName = String.join(" ",
                java.util.stream.Stream.of(user.getFirstName(), user.getLastName())
                        .filter(value -> value != null)
                        .map(String::trim)
                        .filter(value -> !value.isEmpty())
                        .toList());
        return fullName.isBlank() ? user.getUsername() : fullName;
    }

    private void recordActivity(User actor, Project project, String action,
                                UUID invoiceId, String metadata) {
        activityLogRepository.save(ActivityLog.builder()
                .user(actor)
                .workspace(project.getWorkspace())
                .project(project)
                .action(action)
                .entityType("INVOICE")
                .entityId(invoiceId)
                .metadata(metadata)
                .build());
    }

}
