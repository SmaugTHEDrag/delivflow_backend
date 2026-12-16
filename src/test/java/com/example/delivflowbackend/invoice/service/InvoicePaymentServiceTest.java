package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentResponse;
import com.example.delivflowbackend.invoice.dto.RecordInvoicePaymentRequest;
import com.example.delivflowbackend.invoice.dto.ReverseInvoicePaymentRequest;
import com.example.delivflowbackend.invoice.entity.*;
import com.example.delivflowbackend.invoice.repository.InvoicePaymentRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceRepository;
import com.example.delivflowbackend.project.entity.Project;
import com.example.delivflowbackend.project.entity.ProjectStatus;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.workspace.entity.Workspace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InvoicePaymentServiceTest {
    @Mock InvoiceRepository invoiceRepository;
    @Mock InvoicePaymentRepository invoicePaymentRepository;
    @Mock ActivityLogRepository activityLogRepository;
    @Mock CurrentUserService currentUserService;
    @Mock InvoiceService invoiceService;

    private InvoicePaymentService service;
    private User actor;
    private Workspace workspace;
    private Project project;
    private Invoice invoice;

    @BeforeEach
    void setUp() {
        service = new InvoicePaymentService(invoiceRepository, invoicePaymentRepository,
                activityLogRepository, currentUserService, invoiceService);
        actor = new User();
        actor.setId(UUID.randomUUID());
        actor.setUsername("owner");
        workspace = Workspace.builder().id(UUID.randomUUID()).name("Acme").build();
        project = Project.builder()
                .id(UUID.randomUUID())
                .workspace(workspace)
                .name("Website")
                .status(ProjectStatus.ACTIVE)
                .build();
        invoice = Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .status(InvoiceStatus.ISSUED)
                .total(new BigDecimal("100.00"))
                .build();
        when(currentUserService.getCurrentUser()).thenReturn(actor);
        lenient().when(invoiceService.requireProjectAccess(workspace.getId(), project.getId(), actor))
                .thenReturn(project);
    }

    @Test
    void recordsPartialPayment() {
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));
        when(invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()))
                .thenReturn(new BigDecimal("20.00"));
        when(invoicePaymentRepository.saveAndFlush(any(InvoicePayment.class)))
                .thenAnswer(invocation -> {
                    InvoicePayment payment = invocation.getArgument(0);
                    payment.setId(UUID.randomUUID());
                    payment.setCreatedAt(Instant.now());
                    return payment;
                });

        InvoicePaymentResponse response = service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        new BigDecimal("30.00"),
                        LocalDate.now(),
                        InvoicePaymentMethod.BANK_TRANSFER,
                        "TX-1",
                        null));

        assertThat(response.amount()).isEqualByComparingTo("30.00");
        assertThat(response.paymentMethod()).isEqualTo(InvoicePaymentMethod.BANK_TRANSFER);
    }

    @Test
    void rejectsOverpayment() {
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));
        when(invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()))
                .thenReturn(new BigDecimal("90.00"));

        assertThatThrownBy(() -> service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        new BigDecimal("20.00"),
                        LocalDate.now(),
                        InvoicePaymentMethod.CASH,
                        null,
                        null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outstanding balance");
    }

    @Test
    void rejectsPaymentOnDraftInvoice() {
        invoice.setStatus(InvoiceStatus.DRAFT);
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        new BigDecimal("10.00"),
                        LocalDate.now(),
                        InvoicePaymentMethod.CARD,
                        null,
                        null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void rejectsZeroPayment() {
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        BigDecimal.ZERO,
                        LocalDate.now(),
                        InvoicePaymentMethod.OTHER,
                        null,
                        null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativePayment() {
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        new BigDecimal("-1.00"),
                        LocalDate.now(),
                        InvoicePaymentMethod.OTHER,
                        null,
                        null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsPaymentOnVoidInvoice() {
        invoice.setStatus(InvoiceStatus.VOID);
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        new BigDecimal("10.00"),
                        LocalDate.now(),
                        InvoicePaymentMethod.CARD,
                        null,
                        null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void paymentMutationRequiresInvoiceManagerAuthorization() {
        doThrow(new AccessDeniedException("Agency permission required"))
                .when(invoiceService).requireInvoiceManager(project, actor);

        assertThatThrownBy(() -> service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        new BigDecimal("10.00"),
                        LocalDate.now(),
                        InvoicePaymentMethod.CARD,
                        null,
                        null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void reversesPaymentAndRejectsDuplicateReversal() {
        InvoicePayment payment = InvoicePayment.builder()
                .id(UUID.randomUUID())
                .invoice(invoice)
                .amount(new BigDecimal("25.00"))
                .paymentDate(LocalDate.now())
                .paymentMethod(InvoicePaymentMethod.BANK_TRANSFER)
                .createdBy(actor)
                .build();
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));
        when(invoicePaymentRepository.findByIdAndInvoiceIdForUpdate(payment.getId(), invoice.getId()))
                .thenReturn(Optional.of(payment));
        when(invoicePaymentRepository.saveAndFlush(any(InvoicePayment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        InvoicePaymentResponse response = service.reversePayment(
                workspace.getId(), project.getId(), invoice.getId(), payment.getId(),
                new ReverseInvoicePaymentRequest("Duplicate"));

        assertThat(response.reversedAt()).isNotNull();
        assertThatThrownBy(() -> service.reversePayment(
                workspace.getId(), project.getId(), invoice.getId(), payment.getId(),
                new ReverseInvoicePaymentRequest("Duplicate again")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void clientHistoryExcludesReversedPaymentsAndInternalActorMetadata() {
        User client = new User();
        client.setId(UUID.randomUUID());
        client.setUsername("client");
        invoice.setClient(client);
        InvoicePayment active = payment("ACTIVE", null);
        InvoicePayment reversed = payment("REVERSED", Instant.now());
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(invoiceService.requireInvoiceProjectContext(workspace.getId(), project.getId()))
                .thenReturn(project);
        when(invoiceService.findInvoice(workspace.getId(), project.getId(), invoice.getId()))
                .thenReturn(invoice);
        when(invoiceService.isClientInvoiceViewer(project, client)).thenReturn(true);
        when(invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateDescCreatedAtDesc(invoice.getId()))
                .thenReturn(List.of(active, reversed));
        when(invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()))
                .thenReturn(new BigDecimal("25.00"));

        var response = service.listPayments(workspace.getId(), project.getId(), invoice.getId());

        assertThat(response.payments()).hasSize(1);
        assertThat(response.payments().getFirst().id()).isEqualTo(active.getId());
        assertThat(response.payments().getFirst().createdByUserId()).isNull();
        assertThat(response.payments().getFirst().createdByName()).isNull();
        assertThat(response.payments().getFirst().createdAt()).isNull();
        assertThat(response.payments().getFirst().note()).isNull();
        assertThat(response.summary().amountPaid()).isEqualByComparingTo("25.00");
        assertThat(response.summary().outstandingBalance()).isEqualByComparingTo("75.00");
    }

    @Test
    void agencyHistoryKeepsReversedPaymentsAndInternalMetadata() {
        InvoicePayment active = payment("ACTIVE", null);
        InvoicePayment reversed = payment("REVERSED", Instant.now());
        when(invoiceService.requireInvoiceProjectContext(workspace.getId(), project.getId()))
                .thenReturn(project);
        when(invoiceService.findInvoice(workspace.getId(), project.getId(), invoice.getId()))
                .thenReturn(invoice);
        when(invoiceService.isClientInvoiceViewer(project, actor)).thenReturn(false);
        when(invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateDescCreatedAtDesc(invoice.getId()))
                .thenReturn(List.of(active, reversed));
        when(invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()))
                .thenReturn(new BigDecimal("25.00"));

        var response = service.listPayments(workspace.getId(), project.getId(), invoice.getId());

        assertThat(response.payments()).hasSize(2);
        assertThat(response.payments().get(1).reversedAt()).isNotNull();
        assertThat(response.payments().get(1).createdByUserId()).isEqualTo(actor.getId());
        assertThat(response.payments().get(1).createdByName()).isEqualTo("owner");
    }

    @Test
    void clientCannotRecordOrReversePayments() {
        User client = new User();
        client.setId(UUID.randomUUID());
        client.setUsername("client");
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(invoiceService.requireProjectAccess(workspace.getId(), project.getId(), client))
                .thenReturn(project);
        doThrow(new AccessDeniedException("Invoice management denied"))
                .when(invoiceService).requireInvoiceManager(project, client);

        assertThatThrownBy(() -> service.recordPayment(
                workspace.getId(), project.getId(), invoice.getId(),
                new RecordInvoicePaymentRequest(
                        new BigDecimal("10.00"),
                        LocalDate.now(),
                        InvoicePaymentMethod.BANK_TRANSFER,
                        null,
                        null)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.reversePayment(
                workspace.getId(), project.getId(), invoice.getId(), UUID.randomUUID(),
                new ReverseInvoicePaymentRequest("Duplicate")))
                .isInstanceOf(AccessDeniedException.class);

        verify(invoiceRepository, never()).findByIdForUpdate(invoice.getId());
        verify(invoicePaymentRepository, never()).findByIdAndInvoiceIdForUpdate(
                any(), any());
    }

    private InvoicePayment payment(String reference, Instant reversedAt) {
        InvoicePayment payment = InvoicePayment.builder()
                .id(UUID.randomUUID())
                .invoice(invoice)
                .amount(new BigDecimal("25.00"))
                .paymentDate(LocalDate.now())
                .paymentMethod(InvoicePaymentMethod.BANK_TRANSFER)
                .referenceNumber(reference)
                .note("Internal note")
                .createdBy(actor)
                .createdAt(Instant.now())
                .reversedAt(reversedAt)
                .build();
        if (reversedAt != null) {
            payment.setReversedBy(actor);
            payment.setReversalReason("Duplicate");
        }
        return payment;
    }
}
