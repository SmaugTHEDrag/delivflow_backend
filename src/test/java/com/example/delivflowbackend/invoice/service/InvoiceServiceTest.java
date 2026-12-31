package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.invoice.dto.CreateInvoiceRequest;
import com.example.delivflowbackend.invoice.dto.AddInvoiceItemRequest;
import com.example.delivflowbackend.invoice.dto.InvoiceResponse;
import com.example.delivflowbackend.invoice.dto.VoidInvoiceRequest;
import com.example.delivflowbackend.invoice.entity.Invoice;
import com.example.delivflowbackend.invoice.entity.InvoiceItem;
import com.example.delivflowbackend.invoice.entity.InvoiceNumberSequence;
import com.example.delivflowbackend.invoice.entity.InvoiceNumberSequenceId;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
import com.example.delivflowbackend.invoice.repository.InvoiceNumberSequenceRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceItemRepository;
import com.example.delivflowbackend.invoice.repository.InvoicePaymentRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceRepository;
import com.example.delivflowbackend.project.entity.*;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.repository.IUserRepository;
import com.example.delivflowbackend.workspace.entity.*;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {
    @Mock InvoiceRepository invoiceRepository;
    @Mock InvoiceItemRepository invoiceItemRepository;
    @Mock InvoicePaymentRepository invoicePaymentRepository;
    @Mock InvoiceNumberSequenceRepository sequenceRepository;
    @Mock WorkspaceRepository workspaceRepository;
    @Mock ProjectRepository projectRepository;
    @Mock ProjectMemberRepository projectMemberRepository;
    @Mock WorkspaceMemberRepository workspaceMemberRepository;
    @Mock IUserRepository userRepository;
    @Mock ActivityLogRepository activityLogRepository;
    @Mock CurrentUserService currentUserService;

    private InvoiceService service;
    private User owner;
    private User client;
    private Workspace workspace;
    private Project project;

    @BeforeEach
    void setUp() {
        service = new InvoiceService(invoiceRepository, invoiceItemRepository, invoicePaymentRepository, sequenceRepository, workspaceRepository,
                projectRepository, projectMemberRepository, workspaceMemberRepository,
                userRepository, activityLogRepository, currentUserService);

        owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setUsername("owner");
        owner.setEmail("owner@example.com");
        client = new User();
        client.setId(UUID.randomUUID());
        client.setUsername("client");
        client.setFirstName("Client");
        client.setLastName("User");
        client.setEmail("client@example.com");
        workspace = Workspace.builder()
                .id(UUID.randomUUID())
                .name("Acme")
                .slug("acme")
                .owner(owner)
                .build();
        project = Project.builder()
                .id(UUID.randomUUID())
                .workspace(workspace)
                .name("Website")
                .status(ProjectStatus.ACTIVE)
                .createdBy(owner)
                .build();

        lenient().when(currentUserService.getCurrentUser()).thenReturn(owner);
        lenient().when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        lenient().when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), owner.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(WorkspaceMember.builder()
                        .workspace(workspace).user(owner).role(WorkspaceRole.OWNER)
                        .status(MembershipStatus.ACTIVE).build()));
        lenient().when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
    }

    @Test
    void createsDraftForEligibleClient() {
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(userRepository.findById(client.getId())).thenReturn(Optional.of(client));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(invocation -> {
            Invoice invoice = invocation.getArgument(0);
            invoice.setId(UUID.randomUUID());
            invoice.setCreatedAt(Instant.now());
            invoice.setUpdatedAt(Instant.now());
            return invoice;
        });

        InvoiceResponse response = service.createDraft(workspace.getId(), project.getId(),
                new CreateInvoiceRequest(client.getId(), LocalDate.now().plusDays(7), "Launch invoice"));

        assertThat(response.status()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(response.invoiceNumber()).isNull();
        assertThat(response.clientUserId()).isEqualTo(client.getId());
        assertThat(response.currencyCode()).isEqualTo("VND");
        verify(activityLogRepository).save(any());
    }

    @Test
    void rejectsWorkspaceMemberWithoutManagementRole() {
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), owner.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(WorkspaceMember.builder()
                        .workspace(workspace).user(owner).role(WorkspaceRole.MEMBER)
                        .status(MembershipStatus.ACTIVE).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), owner.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createDraft(workspace.getId(), project.getId(),
                new CreateInvoiceRequest(client.getId(), null, null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void addsDecimalItemAndRecalculatesInvoice() {
        Invoice invoice = Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .client(client)
                .status(InvoiceStatus.DRAFT)
                .createdBy(owner)
                .build();
        InvoiceItem savedItem = InvoiceItem.builder()
                .id(UUID.randomUUID())
                .invoice(invoice)
                .name("Consulting")
                .quantity(new BigDecimal("2.500"))
                .unitPrice(new BigDecimal("19.99"))
                .lineTotal(new BigDecimal("49.98"))
                .sortOrder(0)
                .build();
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));
        when(invoiceItemRepository.findMaxSortOrder(invoice.getId())).thenReturn(-1);
        when(invoiceItemRepository.saveAndFlush(any(InvoiceItem.class))).thenAnswer(invocation -> {
            InvoiceItem item = invocation.getArgument(0);
            item.setId(savedItem.getId());
            item.setCreatedAt(Instant.now());
            item.setUpdatedAt(Instant.now());
            return item;
        });
        when(invoiceItemRepository.findByInvoiceIdOrderBySortOrderAsc(invoice.getId()))
                .thenReturn(List.of(savedItem));

        InvoiceResponse response = service.addItem(workspace.getId(), project.getId(),
                invoice.getId(), new AddInvoiceItemRequest(
                        "Consulting", null, new BigDecimal("2.500"), new BigDecimal("19.99")));

        assertThat(response.items()).hasSize(1);
        assertThat(response.subtotal()).isEqualByComparingTo("49.98");
        assertThat(response.total()).isEqualByComparingTo("49.98");
        verify(invoiceItemRepository).saveAndFlush(any(InvoiceItem.class));
    }

    @Test
    void rejectsNegativeQuantityAndNegativeUnitPrice() {
        Invoice invoice = Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .client(client)
                .status(InvoiceStatus.DRAFT)
                .createdBy(owner)
                .build();
        when(invoiceRepository.findByIdForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.addItem(workspace.getId(), project.getId(),
                invoice.getId(), new AddInvoiceItemRequest(
                        "Consulting", null, new BigDecimal("-1"), new BigDecimal("10.00"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.addItem(workspace.getId(), project.getId(),
                invoice.getId(), new AddInvoiceItemRequest(
                        "Consulting", null, new BigDecimal("1"), new BigDecimal("-10.00"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void voidRequiresIssuedStateAndReason() {
        Invoice invoice = Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .client(client)
                .status(InvoiceStatus.DRAFT)
                .createdBy(owner)
                .build();
        when(invoiceRepository.findByIdForUpdate(invoice.getId()))
                .thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.voidInvoice(workspace.getId(), project.getId(),
                invoice.getId(), new VoidInvoiceRequest("Duplicate")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void rejectsCancellationWithActivePayments() {
        Invoice invoice = Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .client(client)
                .status(InvoiceStatus.ISSUED)
                .invoiceNumber("INV-2026-000001")
                .issueDate(LocalDate.now())
                .issuedAt(Instant.now())
                .createdBy(owner)
                .build();
        when(invoiceRepository.findByIdForUpdate(invoice.getId()))
                .thenReturn(Optional.of(invoice));
        when(invoicePaymentRepository.countActiveByInvoiceId(invoice.getId())).thenReturn(1L);

        assertThatThrownBy(() -> service.voidInvoice(workspace.getId(), project.getId(),
                invoice.getId(), new VoidInvoiceRequest("Duplicate")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active payments");
    }

    @Test
    void allowsCancellationAfterAllPaymentsAreReversed() {
        Invoice invoice = Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .client(client)
                .status(InvoiceStatus.ISSUED)
                .invoiceNumber("INV-2026-000001")
                .issueDate(LocalDate.now())
                .issuedAt(Instant.now())
                .createdBy(owner)
                .build();
        when(invoiceRepository.findByIdForUpdate(invoice.getId()))
                .thenReturn(Optional.of(invoice));
        when(invoicePaymentRepository.countActiveByInvoiceId(invoice.getId())).thenReturn(0L);
        when(invoiceRepository.save(invoice)).thenReturn(invoice);

        InvoiceResponse response = service.voidInvoice(workspace.getId(), project.getId(),
                invoice.getId(), new VoidInvoiceRequest("Duplicate"));

        assertThat(response.status()).isEqualTo(InvoiceStatus.VOID);
    }

    @Test
    void clientCanOnlyViewTheirOwnIssuedInvoiceWithoutWorkspaceMembership() {
        Invoice issued = Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .client(client)
                .status(InvoiceStatus.ISSUED)
                .createdBy(owner)
                .build();
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));

        service.requireInvoiceViewAccess(project, client, issued);

        issued.setStatus(InvoiceStatus.DRAFT);
        assertThatThrownBy(() -> service.requireInvoiceViewAccess(project, client, issued))
                .isInstanceOf(ResourceNotFoundException.class);
        issued.setStatus(InvoiceStatus.VOID);
        assertThatThrownBy(() -> service.requireInvoiceViewAccess(project, client, issued))
                .isInstanceOf(ResourceNotFoundException.class);
        issued.setStatus(InvoiceStatus.ISSUED);
        issued.setClient(owner);
        assertThatThrownBy(() -> service.requireInvoiceViewAccess(project, client, issued))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void clientListContainsOnlyOwnIssuedInvoicesAndHidesInternalActorId() {
        User anotherClient = new User();
        anotherClient.setId(UUID.randomUUID());
        Invoice ownIssued = invoiceFor(client, InvoiceStatus.ISSUED);
        Invoice anotherIssued = invoiceFor(anotherClient, InvoiceStatus.ISSUED);
        Invoice ownDraft = invoiceFor(client, InvoiceStatus.DRAFT);
        Invoice ownVoid = invoiceFor(client, InvoiceStatus.VOID);
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(invoiceRepository.findByProjectIdOrderByCreatedAtDesc(project.getId()))
                .thenReturn(List.of(ownIssued, anotherIssued, ownDraft, ownVoid));
        when(invoicePaymentRepository.sumActiveByInvoiceIds(any())).thenReturn(List.of());

        List<InvoiceResponse> response = service.listInvoices(workspace.getId(), project.getId());

        assertThat(response).extracting(InvoiceResponse::id).containsExactly(ownIssued.getId());
        assertThat(response.getFirst().status()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(response.getFirst().createdByUserId()).isNull();
        assertThat(response.getFirst().currencyCode()).isEqualTo("VND");
    }

    @Test
    void revokedProjectMembershipCannotViewAnInvoice() {
        Invoice issued = invoiceFor(client, InvoiceStatus.ISSUED);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requireInvoiceViewAccess(project, client, issued))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void clientInvoiceDetailsHideCreatorIdAndPreserveHistoricalCurrency() {
        Invoice invoice = invoiceFor(client, InvoiceStatus.ISSUED);
        invoice.setCurrencyCode("USD");
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(invoiceRepository.findByIdAndProjectIdAndWorkspaceId(
                invoice.getId(), project.getId(), workspace.getId()))
                .thenReturn(Optional.of(invoice));
        when(invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()))
                .thenReturn(BigDecimal.ZERO);

        InvoiceResponse response = service.getInvoice(
                workspace.getId(), project.getId(), invoice.getId());

        assertThat(response.createdByUserId()).isNull();
        assertThat(response.currencyCode()).isEqualTo("USD");
    }

    @Test
    void clientCannotCreateInvoices() {
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createDraft(workspace.getId(), project.getId(),
                new CreateInvoiceRequest(client.getId(), null, null)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.updateDraft(
                workspace.getId(), project.getId(), UUID.randomUUID(), null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.deleteDraft(
                workspace.getId(), project.getId(), UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.addItem(
                workspace.getId(), project.getId(), UUID.randomUUID(), null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.updateItem(
                workspace.getId(), project.getId(), UUID.randomUUID(), UUID.randomUUID(), null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.removeItem(
                workspace.getId(), project.getId(), UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.issueInvoice(
                workspace.getId(), project.getId(), UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.voidInvoice(
                workspace.getId(), project.getId(), UUID.randomUUID(), null))
                .isInstanceOf(AccessDeniedException.class);

        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test
    void acceptsLargeVndUnitPricesUpToDatabasePrecisionAndRejectsOverflow() {
        Invoice draft = invoiceFor(client, InvoiceStatus.DRAFT);
        draft.setCurrencyCode("VND");
        when(invoiceRepository.findByIdForUpdate(draft.getId())).thenReturn(Optional.of(draft));
        when(invoiceItemRepository.findMaxSortOrder(draft.getId())).thenReturn(0);
        when(invoiceItemRepository.saveAndFlush(any(InvoiceItem.class))).thenAnswer(inv -> {
            InvoiceItem saved = inv.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        when(invoiceItemRepository.findByInvoiceIdOrderBySortOrderAsc(draft.getId())).thenAnswer(inv ->
                List.of(InvoiceItem.builder()
                        .id(UUID.randomUUID())
                        .invoice(draft)
                        .name("Enterprise Retainer")
                        .quantity(new BigDecimal("1.000"))
                        .unitPrice(new BigDecimal("250000000.00"))
                        .lineTotal(new BigDecimal("250000000.00"))
                        .sortOrder(1)
                        .build()));
        when(invoiceRepository.saveAndFlush(draft)).thenReturn(draft);
        when(invoicePaymentRepository.sumActiveByInvoiceId(draft.getId())).thenReturn(BigDecimal.ZERO);

        InvoiceResponse largeVnd = service.addItem(
                workspace.getId(), project.getId(), draft.getId(),
                new AddInvoiceItemRequest("Enterprise Retainer", null,
                        new BigDecimal("1"), new BigDecimal("250000000.00")));
        assertThat(largeVnd.currencyCode()).isEqualTo("VND");
        assertThat(largeVnd.total()).isEqualByComparingTo("250000000.00");

        InvoiceResponse maxBoundary = service.addItem(
                workspace.getId(), project.getId(), draft.getId(),
                new AddInvoiceItemRequest("Max Boundary", null,
                        new BigDecimal("1"), new BigDecimal("9999999999999.99")));
        assertThat(maxBoundary).isNotNull();

        assertThatThrownBy(() -> service.addItem(
                workspace.getId(), project.getId(), draft.getId(),
                new AddInvoiceItemRequest("Exceeds Precision", null,
                        new BigDecimal("1"), new BigDecimal("10000000000000.00"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unit price exceeds");

        assertThatThrownBy(() -> service.addItem(
                workspace.getId(), project.getId(), draft.getId(),
                new AddInvoiceItemRequest("Line Total Overflow", null,
                        new BigDecimal("999999999.999"), new BigDecimal("9999999999999.99"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Line total exceeds");
    }

    private Invoice invoiceFor(User assignedClient, InvoiceStatus status) {
        return Invoice.builder()
                .id(UUID.randomUUID())
                .workspaceId(workspace.getId())
                .project(project)
                .client(assignedClient)
                .status(status)
                .createdBy(owner)
                .workspaceNameSnapshot("Acme")
                .projectNameSnapshot("Website")
                .clientNameSnapshot("Client User")
                .clientEmailSnapshot("client@example.com")
                .build();
    }
}
