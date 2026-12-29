package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.invoice.dto.*;
import com.example.delivflowbackend.invoice.entity.*;
import com.example.delivflowbackend.invoice.repository.InvoiceNumberSequenceRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceItemRepository;
import com.example.delivflowbackend.invoice.repository.InvoicePaymentRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceRepository;
import com.example.delivflowbackend.project.entity.Project;
import com.example.delivflowbackend.project.entity.ProjectMember;
import com.example.delivflowbackend.project.entity.ProjectRole;
import com.example.delivflowbackend.project.entity.ProjectStatus;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.repository.IUserRepository;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.WorkspaceMember;
import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InvoiceService {
    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final InvoicePaymentRepository invoicePaymentRepository;
    private final InvoiceNumberSequenceRepository sequenceRepository;
    private final WorkspaceRepository workspaceRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final IUserRepository userRepository;
    private final ActivityLogRepository activityLogRepository;
    private final CurrentUserService currentUserService;

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 100;

    @Transactional(readOnly = true)
    public List<InvoiceResponse> listInvoices(UUID workspaceId, UUID projectId) {
        return listInvoices(workspaceId, projectId, null, null);
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> listInvoices(
            UUID workspaceId, UUID projectId, Integer page, Integer size) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireInvoiceProjectContext(workspaceId, projectId);
        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        workspaceId, actor.getId(), MembershipStatus.ACTIVE)
                .orElse(null);
        ProjectMember projectMember = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        projectId, actor.getId(), MembershipStatus.ACTIVE)
                .orElse(null);
        if (workspaceMember == null && (projectMember == null
                || projectMember.getRole() != ProjectRole.CLIENT)) {
            throw new AccessDeniedException("Workspace access denied");
        }
        boolean clientViewer = projectMember != null
                && projectMember.getRole() == ProjectRole.CLIENT
                && (workspaceMember == null
                || (workspaceMember.getRole() != WorkspaceRole.OWNER
                && workspaceMember.getRole() != WorkspaceRole.ADMIN));
        List<Invoice> visibleInvoices = invoiceRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .filter(invoice -> invoice.getWorkspaceId() != null
                        && invoice.getWorkspaceId().equals(workspaceId))
                .filter(invoice -> {
                    if (workspaceMember != null && (workspaceMember.getRole() == WorkspaceRole.OWNER
                            || workspaceMember.getRole() == WorkspaceRole.ADMIN)) {
                        return true;
                    }
                    if (projectMember == null) return false;
                    if (projectMember.getRole() == ProjectRole.CLIENT) {
                        return invoice.getStatus() == InvoiceStatus.ISSUED
                                && invoice.getClient().getId().equals(actor.getId());
                    }
                    return true;
                })
                .toList();
        if (visibleInvoices.isEmpty()) return List.of();
        if (page != null || size != null) {
            int safePage = page == null || page < 0 ? 0 : page;
            int safeSize = size == null || size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
            int fromIndex = safePage * safeSize;
            if (fromIndex >= visibleInvoices.size()) {
                return List.of();
            }
            visibleInvoices = visibleInvoices.subList(
                    fromIndex, Math.min(fromIndex + safeSize, visibleInvoices.size()));
        }
        java.util.Map<UUID, BigDecimal> amountsPaid = invoicePaymentRepository
                .sumActiveByInvoiceIds(visibleInvoices.stream().map(Invoice::getId).toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(
                        InvoicePaymentRepository.InvoicePaymentTotal::getInvoiceId,
                        InvoicePaymentRepository.InvoicePaymentTotal::getAmountPaid));
        return visibleInvoices.stream()
                .map(invoice -> toResponse(
                        invoice, amountsPaid.get(invoice.getId()), !clientViewer))
                .toList();
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(UUID workspaceId, UUID projectId, UUID invoiceId) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireInvoiceProjectContext(workspaceId, projectId);
        Invoice invoice = findInvoice(workspaceId, projectId, invoiceId);
        requireInvoiceViewAccess(project, actor, invoice);
        return toResponse(invoice, invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()),
                !isClientInvoiceViewer(project, actor));
    }

    @Transactional
    public InvoiceResponse createDraft(UUID workspaceId, UUID projectId, CreateInvoiceRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);
        validateDueDate(request.dueDate(), null);
        User client = requireEligibleClient(project, request.clientUserId());

        Invoice invoice = Invoice.builder()
                .workspaceId(workspaceId)
                .project(project)
                .client(client)
                .status(InvoiceStatus.DRAFT)
                .dueDate(request.dueDate())
                .description(normalizeDescription(request.description()))
                .createdBy(actor)
                .build();
        invoice = invoiceRepository.save(invoice);
        recordActivity(actor, project, "INVOICE_CREATED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\"}");
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse updateDraft(UUID workspaceId, UUID projectId, UUID invoiceId,
                                       UpdateInvoiceRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);
        Invoice invoice = findInvoice(workspaceId, projectId, invoiceId);
        requireDraft(invoice);
        if (!request.hasUpdates()) {
            throw new IllegalArgumentException("At least one invoice field must be provided");
        }

        if (request.hasClientUserId()) {
            if (request.getClientUserId() == null) {
                throw new IllegalArgumentException("Client is required");
            }
            invoice.setClient(requireEligibleClient(project, request.getClientUserId()));
        }
        if (request.hasDueDate()) {
            validateDueDate(request.getDueDate(), null);
            invoice.setDueDate(request.getDueDate());
        }
        if (request.hasDescription()) {
            invoice.setDescription(normalizeDescription(request.getDescription()));
        }
        invoice = invoiceRepository.save(invoice);
        recordActivity(actor, project, "INVOICE_UPDATED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\"}");
        return toResponse(invoice);
    }

    @Transactional
    public void deleteDraft(UUID workspaceId, UUID projectId, UUID invoiceId) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);
        Invoice invoice = findInvoice(workspaceId, projectId, invoiceId);
        requireDraft(invoice);
        invoiceRepository.delete(invoice);
        recordActivity(actor, project, "INVOICE_DELETED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\"}");
    }

    @Transactional
    public InvoiceResponse addItem(UUID workspaceId, UUID projectId, UUID invoiceId,
                                   AddInvoiceItemRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .filter(item -> item.getProject().getId().equals(projectId)
                        && item.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        requireDraft(invoice);

        validateItemInput(request.name(), request.quantity(), request.unitPrice());
        InvoiceItem item = InvoiceItem.builder()
                .invoice(invoice)
                .name(request.name().trim())
                .description(normalizeDescription(request.description()))
                .quantity(request.quantity().setScale(3, RoundingMode.HALF_UP))
                .unitPrice(request.unitPrice().setScale(2, RoundingMode.HALF_UP))
                .lineTotal(InvoicePricingCalculator.calculateLineTotal(
                        request.quantity(), request.unitPrice()))
                .sortOrder(invoiceItemRepository.findMaxSortOrder(invoiceId) + 1)
                .build();
        invoiceItemRepository.saveAndFlush(item);
        if (invoice.getItems() != null) {
            invoice.getItems().add(item);
        }
        recalculateInvoicePricing(invoice);
        invoiceRepository.saveAndFlush(invoice);
        recordActivity(actor, project, "INVOICE_ITEM_ADDED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\",\"itemId\":\"" + item.getId() + "\"}");
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse updateItem(UUID workspaceId, UUID projectId, UUID invoiceId,
                                      UUID itemId, UpdateInvoiceItemRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .filter(item -> item.getProject().getId().equals(projectId)
                        && item.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        requireDraft(invoice);
        if (!request.hasUpdates()) {
            throw new IllegalArgumentException("At least one item field must be provided");
        }
        InvoiceItem item = invoiceItemRepository.findByIdAndInvoiceId(itemId, invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice item not found"));

        if (request.hasName()) {
            if (request.getName() == null || request.getName().trim().isEmpty()) {
                throw new IllegalArgumentException("Item name is required");
            }
            item.setName(request.getName().trim());
        }
        if (request.hasDescription()) {
            item.setDescription(normalizeDescription(request.getDescription()));
        }
        if (request.hasQuantity()) item.setQuantity(request.getQuantity());
        if (request.hasUnitPrice()) item.setUnitPrice(request.getUnitPrice());

        validateItemInput(item.getName(), item.getQuantity(), item.getUnitPrice());
        item.setQuantity(item.getQuantity().setScale(3, RoundingMode.HALF_UP));
        item.setUnitPrice(item.getUnitPrice().setScale(2, RoundingMode.HALF_UP));
        item.setLineTotal(InvoicePricingCalculator.calculateLineTotal(
                item.getQuantity(), item.getUnitPrice()));
        invoiceItemRepository.saveAndFlush(item);
        recalculateInvoicePricing(invoice);
        invoiceRepository.saveAndFlush(invoice);
        recordActivity(actor, project, "INVOICE_ITEM_UPDATED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\",\"itemId\":\"" + item.getId() + "\"}");
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse removeItem(UUID workspaceId, UUID projectId, UUID invoiceId,
                                      UUID itemId) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .filter(item -> item.getProject().getId().equals(projectId)
                        && item.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        requireDraft(invoice);
        InvoiceItem item = invoiceItemRepository.findByIdAndInvoiceId(itemId, invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice item not found"));

        invoiceItemRepository.delete(item);
        invoiceItemRepository.flush();
        if (invoice.getItems() != null) {
            invoice.getItems().removeIf(existing -> existing.getId().equals(itemId));
        }
        recalculateInvoicePricing(invoice);
        invoiceRepository.saveAndFlush(invoice);
        recordActivity(actor, project, "INVOICE_ITEM_REMOVED", invoice.getId(),
                "{\"invoiceId\":\"" + invoice.getId() + "\",\"itemId\":\"" + itemId + "\"}");
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse issueInvoice(UUID workspaceId, UUID projectId, UUID invoiceId) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);

        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .filter(item -> item.getProject().getId().equals(projectId)
                        && item.getWorkspaceId() != null
                        && item.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (invoice.getStatus() == InvoiceStatus.ISSUED
                || invoice.getStatus() == InvoiceStatus.VOID) {
            throw new ConflictException("Only draft invoices can be issued");
        }
        requireDraft(invoice);

        User client = requireEligibleClient(project, invoice.getClient().getId());
        LocalDate issueDate = LocalDate.now(ZoneOffset.UTC);
        validateDueDate(invoice.getDueDate(), issueDate);
        recalculateInvoicePricing(invoice);
        if (invoice.getItems() == null || invoice.getItems().isEmpty()) {
            throw new ConflictException("At least one invoice item is required to issue the invoice");
        }

        int year = issueDate.getYear();
        InvoiceNumberSequenceId sequenceId = new InvoiceNumberSequenceId(workspaceId, year);
        sequenceRepository.ensureSequenceRow(workspaceId, year);
        InvoiceNumberSequence sequence = sequenceRepository.findById(sequenceId)
                .orElseThrow(() -> new IllegalStateException("Invoice number sequence not found"));
        sequence.setLastNumber(sequence.getLastNumber() + 1);
        sequenceRepository.save(sequence);

        String invoiceNumber = String.format("INV-%d-%06d", year, sequence.getLastNumber());
        Instant now = Instant.now();
        invoice.setInvoiceNumber(invoiceNumber);
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setIssueDate(issueDate);
        invoice.setIssuedAt(now);
        invoice.setWorkspaceNameSnapshot(project.getWorkspace().getName());
        invoice.setProjectNameSnapshot(project.getName());
        invoice.setClientNameSnapshot(displayName(client));
        invoice.setClientEmailSnapshot(client.getEmail());
        invoice = invoiceRepository.saveAndFlush(invoice);

        recordActivity(actor, project, "INVOICE_ISSUED", invoice.getId(),
                "{\"invoiceNumber\":\"" + escapeJson(invoiceNumber) + "\"}");
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse voidInvoice(UUID workspaceId, UUID projectId, UUID invoiceId,
                                       VoidInvoiceRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireInvoiceManager(project, actor);
        requireActiveProject(project);
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .filter(item -> item.getProject().getId().equals(projectId)
                        && item.getWorkspaceId() != null
                        && item.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (invoice.getStatus() != InvoiceStatus.ISSUED) {
            throw new ConflictException("Only issued invoices can be voided");
        }
        if (invoicePaymentRepository.countActiveByInvoiceId(invoiceId) > 0) {
            throw new ConflictException("Invoices with active payments must be reversed before cancellation");
        }
        String reason = request.reason().trim();
        invoice.setStatus(InvoiceStatus.VOID);
        invoice.setVoidedAt(Instant.now());
        invoice.setVoidReason(reason);
        invoice = invoiceRepository.save(invoice);
        recordActivity(actor, project, "INVOICE_VOIDED", invoice.getId(),
                "{\"invoiceNumber\":\"" + escapeJson(invoice.getInvoiceNumber()) + "\"}");
        return toResponse(invoice);
    }

    public Project requireProjectAccess(UUID workspaceId, UUID projectId, User actor) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));
        if (workspace.getArchivedAt() != null) {
            throw new ResourceNotFoundException("Workspace not found");
        }
        workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                        workspaceId, actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!project.getWorkspace().getId().equals(workspaceId)) {
            throw new ResourceNotFoundException("Project not found in this workspace");
        }
        return project;
    }

    public Project requireInvoiceProjectContext(UUID workspaceId, UUID projectId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .filter(item -> item.getArchivedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!project.getWorkspace().getId().equals(workspace.getId())) {
            throw new ResourceNotFoundException("Project not found in this workspace");
        }
        return project;
    }

    public void requireInvoiceViewAccess(Project project, User actor) {
        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        project.getWorkspace().getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElse(null);
        if (workspaceMember != null && (workspaceMember.getRole() == WorkspaceRole.OWNER
                || workspaceMember.getRole() == WorkspaceRole.ADMIN)) {
            return;
        }
        ProjectMember member = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        project.getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Project access denied"));
        if (member.getRole() == ProjectRole.CLIENT) {
            throw new AccessDeniedException("Clients cannot access agency invoices");
        }
    }

    public void requireInvoiceViewAccess(Project project, User actor, Invoice invoice) {
        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        project.getWorkspace().getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElse(null);
        if (workspaceMember != null && (workspaceMember.getRole() == WorkspaceRole.OWNER
                || workspaceMember.getRole() == WorkspaceRole.ADMIN)) {
            return;
        }
        ProjectMember member = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        project.getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Project access denied"));
        if (member.getRole() == ProjectRole.CLIENT) {
            if (invoice.getStatus() != InvoiceStatus.ISSUED
                    || !invoice.getClient().getId().equals(actor.getId())) {
                throw new ResourceNotFoundException("Invoice not found");
            }
            return;
        }
        if (workspaceMember == null) {
            throw new AccessDeniedException("Workspace access denied");
        }
    }

    public boolean isClientInvoiceViewer(Project project, User actor) {
        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        project.getWorkspace().getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElse(null);
        if (workspaceMember != null && (workspaceMember.getRole() == WorkspaceRole.OWNER
                || workspaceMember.getRole() == WorkspaceRole.ADMIN)) {
            return false;
        }
        ProjectMember member = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        project.getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Project access denied"));
        return member.getRole() == ProjectRole.CLIENT;
    }

    public void requireInvoiceManager(Project project, User actor) {
        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        project.getWorkspace().getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));
        if (workspaceMember.getRole() == WorkspaceRole.OWNER
                || workspaceMember.getRole() == WorkspaceRole.ADMIN) {
            return;
        }
        ProjectMember member = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        project.getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Invoice management denied"));
        if (member.getRole() != ProjectRole.ADMIN
                && member.getRole() != ProjectRole.AGENCY_OWNER) {
            throw new AccessDeniedException("Invoice management denied");
        }
    }

    private User requireEligibleClient(Project project, UUID clientUserId) {
        projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                        project.getId(), clientUserId, MembershipStatus.ACTIVE)
                .filter(member -> member.getRole() == ProjectRole.CLIENT)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Client must be an active project member"));
        return userRepository.findById(clientUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Client not found"));
    }

    public Invoice findInvoice(UUID workspaceId, UUID projectId, UUID invoiceId) {
        return invoiceRepository.findByIdAndProjectIdAndWorkspaceId(
                        invoiceId, projectId, workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
    }

    private void requireDraft(Invoice invoice) {
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new ConflictException("Only draft invoices can be modified");
        }
    }

    public void requireActiveProject(Project project) {
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ConflictException("Archived projects cannot be changed");
        }
    }

    private void validateItemInput(String name, BigDecimal quantity, BigDecimal unitPrice) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Item name is required");
        }
        if (name.trim().length() > 200) {
            throw new IllegalArgumentException("Item name must not exceed 200 characters");
        }
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        if (quantity.scale() > 3 || quantity.precision() - quantity.scale() > 9) {
            throw new IllegalArgumentException("Quantity exceeds the supported precision");
        }
        if (quantity.compareTo(new BigDecimal("999999999.999")) > 0) {
            throw new IllegalArgumentException("Quantity exceeds the supported maximum");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Unit price must not be negative");
        }
        if (unitPrice.scale() > 2 || unitPrice.precision() - unitPrice.scale() > 13) {
            throw new IllegalArgumentException("Unit price exceeds the supported precision");
        }
        BigDecimal maxUnitPrice = new BigDecimal("9999999999999.99");
        if (unitPrice.compareTo(maxUnitPrice) > 0) {
            throw new IllegalArgumentException("Unit price exceeds the supported maximum");
        }
        BigDecimal maxTotal = new BigDecimal("99999999999999999.99");
        BigDecimal lineTotal = InvoicePricingCalculator.calculateLineTotal(quantity, unitPrice);
        if (lineTotal.compareTo(maxTotal) > 0) {
            throw new IllegalArgumentException("Line total exceeds the supported maximum");
        }
    }

    private void recalculateInvoicePricing(Invoice invoice) {
        BigDecimal subtotal = invoiceItemRepository.findByInvoiceIdOrderBySortOrderAsc(invoice.getId())
                .stream()
                .map(InvoiceItem::getLineTotal)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        if (subtotal.compareTo(new BigDecimal("99999999999999999.99")) > 0) {
            throw new IllegalArgumentException("Invoice total exceeds the supported maximum");
        }
        invoice.setSubtotal(subtotal);
        invoice.setTotal(subtotal);
    }

    private void validateDueDate(LocalDate dueDate, LocalDate issueDate) {
        if (dueDate != null && issueDate != null && dueDate.isBefore(issueDate)) {
            throw new IllegalArgumentException("Due date must not precede issue date");
        }
    }

    private String normalizeDescription(String description) {
        if (description == null) return null;
        String normalized = description.trim();
        return normalized.isEmpty() ? null : normalized;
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

    private String escapeJson(String value) {
        return value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }

    private InvoiceResponse toResponse(Invoice invoice) {
        return toResponse(invoice, invoicePaymentRepository.sumActiveByInvoiceId(invoice.getId()), true);
    }

    private InvoiceResponse toResponse(Invoice invoice, BigDecimal paidAmount) {
        return toResponse(invoice, paidAmount, true);
    }

    private InvoiceResponse toResponse(
            Invoice invoice, BigDecimal paidAmount, boolean includeInternalActorDetails) {
        boolean issued = invoice.getStatus() == InvoiceStatus.ISSUED
                || invoice.getStatus() == InvoiceStatus.VOID;
        String clientName = issued
                ? invoice.getClientNameSnapshot()
                : displayName(invoice.getClient());
        String clientEmail = issued
                ? invoice.getClientEmailSnapshot()
                : invoice.getClient().getEmail();
        String workspaceName = issued
                ? invoice.getWorkspaceNameSnapshot()
                : invoice.getProject().getWorkspace().getName();
        String projectName = issued
                ? invoice.getProjectNameSnapshot()
                : invoice.getProject().getName();
        InvoicePaymentSummaryResponse paymentSummary = InvoicePaymentCalculator.summarize(
                invoice.getStatus(), invoice.getTotal(), paidAmount);
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getWorkspaceId(),
                invoice.getProject().getId(),
                invoice.getClient().getId(),
                invoice.getInvoiceNumber(),
                invoice.getStatus(),
                invoice.getIssueDate(),
                invoice.getDueDate(),
                invoice.getDescription(),
                workspaceName,
                projectName,
                clientName,
                clientEmail,
                includeInternalActorDetails ? invoice.getCreatedBy().getId() : null,
                invoice.getCreatedAt(),
                invoice.getUpdatedAt(),
                invoice.getIssuedAt(),
                invoice.getVoidedAt(),
                invoice.getVoidReason(),
                invoice.getItems() == null ? List.of() : invoice.getItems().stream()
                        .sorted(java.util.Comparator.comparing(InvoiceItem::getSortOrder))
                        .map(item -> new InvoiceItemResponse(
                                item.getId(),
                                item.getName(),
                                item.getDescription(),
                                item.getQuantity(),
                                item.getUnitPrice(),
                                item.getLineTotal(),
                                item.getSortOrder(),
                                item.getCreatedAt(),
                                item.getUpdatedAt()))
                        .toList(),
                invoice.getSubtotal(),
                invoice.getTotal(),
                paymentSummary.amountPaid(),
                paymentSummary.outstandingBalance(),
                paymentSummary.paymentStatus(),
                invoice.getCurrencyCode());
    }
}
