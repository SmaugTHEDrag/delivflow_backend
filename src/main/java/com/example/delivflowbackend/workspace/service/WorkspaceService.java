package com.example.delivflowbackend.workspace.service;

import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.project.dto.CreateProjectRequest;
import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.project.dto.UpdateProjectRequest;
import com.example.delivflowbackend.project.dto.AssignProjectMemberRequest;
import com.example.delivflowbackend.project.dto.UpdateProjectMemberRoleRequest;
import com.example.delivflowbackend.project.entity.*;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.project.service.ProjectCreationService;
import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import com.example.delivflowbackend.deliverable.entity.Notification;
import com.example.delivflowbackend.deliverable.entity.NotificationChannel;
import com.example.delivflowbackend.deliverable.entity.NotificationStatus;
import com.example.delivflowbackend.deliverable.entity.DeliverableStatus;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.deliverable.repository.DeliverableRepository;
import com.example.delivflowbackend.deliverable.repository.NotificationRepository;
import com.example.delivflowbackend.deliverable.dto.ActivityResponse;
import com.example.delivflowbackend.invoice.entity.Invoice;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
import com.example.delivflowbackend.invoice.repository.InvoicePaymentRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceRepository;
import com.example.delivflowbackend.invoice.service.InvoicePaymentCalculator;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.repository.IUserRepository;
import com.example.delivflowbackend.workspace.dto.CreateWorkspaceRequest;
import com.example.delivflowbackend.workspace.dto.AddWorkspaceMemberRequest;
import com.example.delivflowbackend.workspace.dto.MemberResponse;
import com.example.delivflowbackend.workspace.dto.UpdateWorkspaceMemberRoleRequest;
import com.example.delivflowbackend.workspace.dto.UpdateWorkspaceRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceResponse;
import com.example.delivflowbackend.workspace.dto.WorkspaceStatisticsResponse;
import com.example.delivflowbackend.workspace.dto.WorkspaceDeliverableInsightsResponse;
import com.example.delivflowbackend.workspace.dto.WorkspaceFinancialInsightsResponse;
import com.example.delivflowbackend.workspace.entity.*;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class WorkspaceService {
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final IUserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final ProjectCreationService projectCreationService;
    private final ActivityLogRepository activityLogRepository;
    private final NotificationRepository notificationRepository;
    private final DeliverableRepository deliverableRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoicePaymentRepository invoicePaymentRepository;

    private static final int MAX_SLUG_LENGTH = 100;
    private static final int SLUG_SUFFIX_LENGTH = 6;
    private static final int MAX_GENERATED_SLUG_RETRIES = 3;

    @Transactional
    public WorkspaceResponse createWorkspace(CreateWorkspaceRequest request) {
        User creator = currentUserService.getCurrentUser();
        String name = request.name().trim();
        boolean explicitSlug = request.slug() != null && !request.slug().isBlank();
        String baseSlug = normalizeSlug(request.slug(), name);

        if (explicitSlug && workspaceRepository.existsBySlugAndArchivedAtIsNull(baseSlug)) {
            throw new ConflictException("Workspace slug already exists");
        }

        Workspace workspace = saveWorkspaceWithSlug(creator, name, baseSlug, explicitSlug);

        WorkspaceMember membership = WorkspaceMember.builder()
                .id(new WorkspaceMemberId(workspace.getId(), creator.getId()))
                .workspace(workspace)
                .user(creator)
                .role(WorkspaceRole.OWNER)
                .status(MembershipStatus.ACTIVE)
                .joinedAt(Instant.now())
                .build();
        workspaceMemberRepository.save(membership);
        return toWorkspaceResponse(workspace, WorkspaceRole.OWNER);
    }

    private Workspace saveWorkspaceWithSlug(
            User creator,
            String name,
            String baseSlug,
            boolean explicitSlug) {
        if (explicitSlug) {
            try {
                return workspaceRepository.save(Workspace.builder()
                        .name(name)
                        .slug(baseSlug)
                        .owner(creator)
                        .build());
            } catch (DataIntegrityViolationException ex) {
                throw new ConflictException("Workspace slug already exists");
            }
        }

        for (int attempt = 0; attempt < MAX_GENERATED_SLUG_RETRIES; attempt++) {
            String candidateSlug = attempt == 0
                    ? resolveAvailableGeneratedSlug(baseSlug)
                    : appendSlugSuffix(baseSlug);
            try {
                return workspaceRepository.save(Workspace.builder()
                        .name(name)
                        .slug(candidateSlug)
                        .owner(creator)
                        .build());
            } catch (DataIntegrityViolationException ignored) {
                // Retry with a fresh random suffix
            }
        }
        throw new ConflictException("Workspace slug already exists");
    }

    private String resolveAvailableGeneratedSlug(String baseSlug) {
        if (!workspaceRepository.existsBySlugAndArchivedAtIsNull(baseSlug)) {
            return baseSlug;
        }
        for (int i = 0; i < MAX_GENERATED_SLUG_RETRIES; i++) {
            String candidate = appendSlugSuffix(baseSlug);
            if (!workspaceRepository.existsBySlugAndArchivedAtIsNull(candidate)) {
                return candidate;
            }
        }
        return appendSlugSuffix(baseSlug);
    }

    private String appendSlugSuffix(String baseSlug) {
        int maxPrefixLength = MAX_SLUG_LENGTH - SLUG_SUFFIX_LENGTH - 1;
        String prefix = baseSlug.length() <= maxPrefixLength
                ? baseSlug
                : baseSlug.substring(0, maxPrefixLength).replaceAll("-+$", "");
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, SLUG_SUFFIX_LENGTH);
        return prefix.isBlank() ? suffix : prefix + "-" + suffix;
    }

    @Transactional(readOnly = true)
    public List<WorkspaceResponse> listWorkspaces() {
        User user = currentUserService.getCurrentUser();
        return workspaceRepository.findActiveWorkspacesForUser(user.getId(), MembershipStatus.ACTIVE)
                .stream()
                .map(workspace -> {
                    WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
                    return toWorkspaceResponse(workspace, membership.getRole());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public WorkspaceResponse getWorkspace(UUID workspaceId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
        return toWorkspaceResponse(workspace, membership.getRole());
    }

    @Transactional(readOnly = true)
    public WorkspaceStatisticsResponse getWorkspaceStatistics(UUID workspaceId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);

        long active = 0;
        long completed = 0;
        long onHold = 0;
        long archived = 0;

        if (isWorkspaceManager(membership)) {
            for (Object[] row : projectRepository.countByWorkspaceAndStatus(workspaceId)) {
                ProjectStatus status = (ProjectStatus) row[0];
                long count = (Long) row[1];
                switch (status) {
                    case ACTIVE -> active = count;
                    case COMPLETED -> completed = count;
                    case ON_HOLD -> onHold = count;
                    case ARCHIVED -> archived = count;
                }
            }
        } else {
            for (Project project : projectRepository.findActiveAssignedProjects(
                    workspaceId, user.getId(), MembershipStatus.ACTIVE)) {
                switch (project.getStatus()) {
                    case ACTIVE -> active++;
                    case COMPLETED -> completed++;
                    case ON_HOLD -> onHold++;
                    case ARCHIVED -> archived++;
                }
            }
        }

        return new WorkspaceStatisticsResponse(
                active + completed + onHold + archived,
                active,
                completed,
                onHold,
                archived);
    }

    @Transactional(readOnly = true)
    public WorkspaceDeliverableInsightsResponse getWorkspaceDeliverableInsights(UUID workspaceId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);

        List<Object[]> rows = new ArrayList<>();
        if (isWorkspaceManager(membership)) {
            rows.addAll(deliverableRepository.countByWorkspaceAndStatus(workspaceId));
        } else {
            List<ProjectMember> activeMemberships = activeWorkspaceProjectMemberships(workspaceId, user.getId());
            List<UUID> agencyProjectIds = activeMemberships.stream()
                    .filter(pm -> pm.getRole() != ProjectRole.CLIENT)
                    .map(pm -> pm.getProject().getId())
                    .toList();
            List<UUID> clientProjectIds = activeMemberships.stream()
                    .filter(pm -> pm.getRole() == ProjectRole.CLIENT)
                    .map(pm -> pm.getProject().getId())
                    .toList();
            if (!agencyProjectIds.isEmpty()) {
                rows.addAll(deliverableRepository.countByProjectIdInAndStatus(agencyProjectIds));
            }
            if (!clientProjectIds.isEmpty()) {
                rows.addAll(deliverableRepository.countByProjectIdInAndStatusExcludingDraft(
                        clientProjectIds, DeliverableStatus.DRAFT));
            }
        }

        long draft = 0;
        long inReview = 0;
        long changesRequested = 0;
        long approved = 0;
        long archived = 0;
        for (Object[] row : rows) {
            DeliverableStatus status = (DeliverableStatus) row[0];
            long count = (Long) row[1];
            switch (status) {
                case DRAFT -> draft += count;
                case IN_REVIEW -> inReview += count;
                case CHANGES_REQUESTED -> changesRequested += count;
                case APPROVED -> approved += count;
                case ARCHIVED -> archived += count;
            }
        }

        return new WorkspaceDeliverableInsightsResponse(
                draft + inReview + changesRequested + approved + archived,
                draft,
                inReview,
                changesRequested,
                approved,
                archived,
                inReview);
    }

    @Transactional(readOnly = true)
    public WorkspaceFinancialInsightsResponse getWorkspaceFinancialInsights(UUID workspaceId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
        if (membership.getRole() != WorkspaceRole.OWNER
                && membership.getRole() != WorkspaceRole.ADMIN) {
            throw new AccessDeniedException("Only workspace owners or administrators can view financial insights");
        }

        List<Invoice> issuedInvoices = invoiceRepository.findByWorkspaceIdAndStatus(
                workspaceId, InvoiceStatus.ISSUED);
        Set<String> excludedCurrencies = new TreeSet<>();
        List<Invoice> vndInvoices = new ArrayList<>();
        for (Invoice invoice : issuedInvoices) {
            if ("VND".equalsIgnoreCase(invoice.getCurrencyCode())) {
                vndInvoices.add(invoice);
            } else {
                excludedCurrencies.add(
                        invoice.getCurrencyCode() == null ? "UNKNOWN" : invoice.getCurrencyCode());
            }
        }

        List<UUID> invoiceIds = vndInvoices.stream().map(Invoice::getId).toList();
        java.util.Map<UUID, BigDecimal> paidByInvoice = new java.util.HashMap<>();
        if (!invoiceIds.isEmpty()) {
            for (InvoicePaymentRepository.InvoicePaymentTotal total
                    : invoicePaymentRepository.sumActiveByInvoiceIds(invoiceIds)) {
                paidByInvoice.put(total.getInvoiceId(),
                        normalizeMoney(total.getAmountPaid()));
            }
        }

        BigDecimal totalInvoiced = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPaid = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        long unpaid = 0;
        long partiallyPaid = 0;
        long paid = 0;
        long overdue = 0;
        LocalDate today = LocalDate.now();

        for (Invoice invoice : vndInvoices) {
            BigDecimal invoiceTotal = normalizeMoney(invoice.getTotal());
            BigDecimal amountPaid = paidByInvoice.getOrDefault(
                    invoice.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            var summary = InvoicePaymentCalculator.summarize(
                    InvoiceStatus.ISSUED, invoiceTotal, amountPaid);
            InvoicePaymentStatus status = summary.paymentStatus();

            totalInvoiced = totalInvoiced.add(invoiceTotal);
            totalPaid = totalPaid.add(amountPaid);
            outstanding = outstanding.add(summary.outstandingBalance());
            if (status == InvoicePaymentStatus.UNPAID) unpaid++;
            else if (status == InvoicePaymentStatus.PARTIALLY_PAID) partiallyPaid++;
            else if (status == InvoicePaymentStatus.PAID) paid++;

            if (invoice.getDueDate() != null
                    && invoice.getDueDate().isBefore(today)
                    && summary.outstandingBalance().compareTo(BigDecimal.ZERO) > 0) {
                overdue++;
            }
        }

        totalInvoiced = normalizeMoney(totalInvoiced);
        totalPaid = normalizeMoney(totalPaid);
        outstanding = normalizeMoney(outstanding);
        return new WorkspaceFinancialInsightsResponse(
                totalInvoiced,
                totalPaid,
                outstanding,
                unpaid,
                partiallyPaid,
                paid,
                overdue,
                "VND",
                !excludedCurrencies.isEmpty(),
                List.copyOf(excludedCurrencies));
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> getWorkspaceActivity(UUID workspaceId) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);

        List<ActivityLog> activities;
        Set<UUID> clientProjectIds = new HashSet<>();
        Set<UUID> hiddenDraftIds = new HashSet<>();

        if (isWorkspaceManager(membership)) {
            activities = activityLogRepository.findByWorkspaceIdOrderByCreatedAtDesc(
                    workspaceId, PageRequest.of(0, 50));
        } else {
            List<ProjectMember> activeMemberships = activeWorkspaceProjectMemberships(workspaceId, actor.getId());
            List<UUID> authorizedProjectIds = activeMemberships.stream()
                    .map(pm -> pm.getProject().getId())
                    .toList();
            if (authorizedProjectIds.isEmpty()) {
                return List.of();
            }
            for (ProjectMember pm : activeMemberships) {
                if (pm.getRole() == ProjectRole.CLIENT) {
                    clientProjectIds.add(pm.getProject().getId());
                }
            }
            if (!clientProjectIds.isEmpty()) {
                for (var deliverable : deliverableRepository.findByProjectIdInOrderByCreatedAtDesc(clientProjectIds)) {
                    if (deliverable.getStatus() == DeliverableStatus.DRAFT) {
                        hiddenDraftIds.add(deliverable.getId());
                    }
                }
            }
            activities = activityLogRepository.findByWorkspaceIdAndProjectIdInOrderByCreatedAtDesc(
                    workspaceId, authorizedProjectIds, PageRequest.of(0, 50));
        }

        Set<UUID> clientScopedProjects = clientProjectIds;
        Set<UUID> privateDraftIds = hiddenDraftIds;
        return activities.stream()
                .filter(activity -> {
                    UUID activityProjectId = activity.getProject() == null ? null : activity.getProject().getId();
                    if (activityProjectId == null || !clientScopedProjects.contains(activityProjectId)) {
                        return true;
                    }
                    return !isClientHiddenActivity(activity)
                            && !("DELIVERABLE".equals(activity.getEntityType())
                            && activity.getEntityId() != null
                            && privateDraftIds.contains(activity.getEntityId()));
                })
                .map(activity -> new ActivityResponse(
                        activity.getId(),
                        activity.getUser() == null ? null : activity.getUser().getId(),
                        activity.getUser() == null ? null : activityDisplayName(activity.getUser()),
                        activity.getUser() == null ? null : activity.getUser().getAvatarUrl(),
                        activity.getAction(),
                        activity.getEntityType(),
                        activity.getEntityId(),
                        activity.getMetadata(),
                        activity.getCreatedAt()))
                .toList();
    }

    private boolean isWorkspaceManager(WorkspaceMember membership) {
        return membership.getRole() == WorkspaceRole.OWNER || membership.getRole() == WorkspaceRole.ADMIN;
    }

    private List<ProjectMember> activeWorkspaceProjectMemberships(UUID workspaceId, UUID userId) {
        return projectMemberRepository.findWorkspaceProjectMemberships(workspaceId, userId).stream()
                .filter(pm -> pm.getStatus() == MembershipStatus.ACTIVE && pm.getProject() != null)
                .toList();
    }

    private boolean isClientHiddenActivity(ActivityLog activity) {
        String action = activity.getAction();
        String entityType = activity.getEntityType();
        if ("INVOICE".equals(entityType) || "INVOICE_PAYMENT".equals(entityType)) {
            return true;
        }
        if (action == null) {
            return false;
        }
        return "DELIVERABLE_CREATED".equals(action)
                || "DELIVERABLE_REVISION_CREATED".equals(action)
                || action.startsWith("INVOICE_")
                || action.startsWith("PAYMENT_");
    }

    @Transactional
    public WorkspaceResponse updateWorkspace(UUID workspaceId, UpdateWorkspaceRequest request) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
        requireWorkspaceMemberManager(membership);

        if (request.name() == null && request.slug() == null) {
            throw new IllegalArgumentException("At least one workspace field must be provided");
        }
        String name = request.name() == null ? workspace.getName() : request.name().trim();
        if (name.isBlank()) {
            throw new IllegalArgumentException("Workspace name must not be blank");
        }
        String slug = request.slug() == null
                ? workspace.getSlug()
                : normalizeSlug(request.slug(), name);
        if (!slug.equals(workspace.getSlug())
                && workspaceRepository.existsBySlugAndArchivedAtIsNullAndIdNot(slug, workspaceId)) {
            throw new ConflictException("Workspace slug already exists");
        }

        workspace.setName(name);
        workspace.setSlug(slug);
        try {
            workspace = workspaceRepository.save(workspace);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Workspace slug already exists");
        }
        return toWorkspaceResponse(workspace, membership.getRole());
    }

    @Transactional
    public void archiveWorkspace(UUID workspaceId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
        if (membership.getRole() != WorkspaceRole.OWNER) {
            throw new AccessDeniedException("Only the workspace owner can archive this workspace");
        }
        workspace.setArchivedAt(Instant.now());
        workspaceRepository.save(workspace);
    }

    @Transactional
    public ProjectResponse createProject(UUID workspaceId, CreateProjectRequest request) {
        return projectCreationService.createProject(workspaceId, request);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> listProjects(UUID workspaceId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);

        List<Project> projects;
        if (membership.getRole() == WorkspaceRole.OWNER
                || membership.getRole() == WorkspaceRole.ADMIN) {
            projects = projectRepository.findByWorkspaceIdOrderByCreatedAtAsc(workspaceId);
        } else {
            projects = projectRepository.findActiveAssignedProjects(
                    workspaceId, user.getId(), MembershipStatus.ACTIVE);
        }
        return projectCreationService.toProjectResponses(projects);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(UUID workspaceId, UUID projectId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
        Project project = findProjectInWorkspace(workspaceId, projectId);

        if (membership.getRole() != WorkspaceRole.OWNER
                && membership.getRole() != WorkspaceRole.ADMIN
                && projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                        projectId, user.getId(), MembershipStatus.ACTIVE).isEmpty()) {
            throw new AccessDeniedException("Project access denied");
        }
        return projectCreationService.toProjectResponse(project);
    }

    @Transactional
    public ProjectResponse updateProject(
            UUID workspaceId, UUID projectId, UpdateProjectRequest request) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
        Project project = findProjectInWorkspace(workspaceId, projectId);
        requireProjectMemberManager(membership, project, user);
        requireActiveProject(project);

        if (request.name() == null && request.description() == null) {
            throw new IllegalArgumentException("At least one project field must be provided");
        }
        if (request.name() != null) {
            String name = request.name().trim();
            if (name.isBlank()) {
                throw new IllegalArgumentException("Project name must not be blank");
            }
            project.setName(name);
        }
        if (request.description() != null) {
            String description = request.description().trim();
            project.setDescription(description.isEmpty() ? null : description);
        }
        project = projectRepository.save(project);
        recordActivity(user, project, "PROJECT_UPDATED", "PROJECT", project.getId(), "{}");
        return projectCreationService.toProjectResponse(project);
    }

    @Transactional
    public void archiveProject(UUID workspaceId, UUID projectId) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, user);
        Project project = findProjectInWorkspace(workspaceId, projectId);
        requireProjectMemberManager(membership, project, user);
        project.setStatus(ProjectStatus.ARCHIVED);
        projectRepository.save(project);
        recordActivity(user, project, "PROJECT_ARCHIVED", "PROJECT", project.getId(), "{}");
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listWorkspaceMembers(UUID workspaceId) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        requireActiveWorkspaceMember(workspace, currentUser);
        return workspaceMemberRepository
                .findByIdWorkspaceIdAndStatusOrderByCreatedAtAsc(
                        workspaceId, MembershipStatus.ACTIVE)
                .stream()
                .map(member -> toMemberResponse(member.getUser(), member.getRole().name()))
                .toList();
    }

    @Transactional
    public MemberResponse addWorkspaceMember(UUID workspaceId, AddWorkspaceMemberRequest request) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember manager = requireActiveWorkspaceMember(workspace, currentUser);
        requireWorkspaceMemberManager(manager);
        if (request.role() == WorkspaceRole.OWNER) {
            throw new IllegalArgumentException("Workspace ownership cannot be assigned through member invitation");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User target = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("No active DelivFlow user exists for this email"));
        if (workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspaceId, target.getId(), MembershipStatus.ACTIVE).isPresent()) {
            throw new ConflictException("User is already a workspace member");
        }

        WorkspaceMember existing = workspaceMemberRepository
                .findById(new WorkspaceMemberId(workspaceId, target.getId()))
                .orElse(null);
        WorkspaceMember membership;
        if (existing == null) {
            membership = WorkspaceMember.builder()
                    .id(new WorkspaceMemberId(workspaceId, target.getId()))
                    .workspace(workspace)
                    .user(target)
                    .role(request.role())
                    .status(MembershipStatus.ACTIVE)
                    .joinedAt(Instant.now())
                    .build();
        } else {
            membership = existing;
            membership.setRole(request.role());
            membership.setStatus(MembershipStatus.ACTIVE);
            membership.setJoinedAt(Instant.now());
        }
        membership = workspaceMemberRepository.save(membership);
        return toMemberResponse(membership.getUser(), membership.getRole().name());
    }

    @Transactional
    public MemberResponse updateWorkspaceMemberRole(
            UUID workspaceId, UUID userId, UpdateWorkspaceMemberRoleRequest request) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember manager = requireActiveWorkspaceMember(workspace, currentUser);
        requireWorkspaceMemberManager(manager);
        WorkspaceMember target = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        workspaceId, userId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace member not found"));

        if (target.getRole() == WorkspaceRole.OWNER || request.role() == WorkspaceRole.OWNER) {
            throw new IllegalArgumentException("Workspace ownership cannot be changed through member management");
        }
        target.setRole(request.role());
        target = workspaceMemberRepository.save(target);
        return toMemberResponse(target.getUser(), target.getRole().name());
    }

    @Transactional
    public void removeWorkspaceMember(UUID workspaceId, UUID userId) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember manager = requireActiveWorkspaceMember(workspace, currentUser);
        requireWorkspaceMemberManager(manager);
        WorkspaceMember target = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        workspaceId, userId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace member not found"));
        if (target.getRole() == WorkspaceRole.OWNER) {
            throw new IllegalArgumentException("The workspace owner cannot be removed");
        }

        workspaceMemberRepository.delete(target);
        workspaceMemberRepository.flush();
        for (ProjectMember projectMember : projectMemberRepository.findWorkspaceProjectMemberships(
                workspaceId, userId)) {
            projectMemberRepository.delete(projectMember);
        }
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listProjectMembers(UUID workspaceId, UUID projectId) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember workspaceMember = requireActiveWorkspaceMember(workspace, currentUser);
        Project project = findProjectInWorkspace(workspaceId, projectId);
        if (workspaceMember.getRole() != WorkspaceRole.OWNER
                && workspaceMember.getRole() != WorkspaceRole.ADMIN
                && projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                        projectId, currentUser.getId(), MembershipStatus.ACTIVE).isEmpty()) {
            throw new AccessDeniedException("Project access denied");
        }
        return projectMemberRepository
                .findByIdProjectIdAndStatusOrderByCreatedAtAsc(
                        project.getId(), MembershipStatus.ACTIVE)
                .stream()
                .map(member -> toMemberResponse(member.getUser(), member.getRole().name()))
                .toList();
    }

    @Transactional
    public MemberResponse assignProjectMember(
            UUID workspaceId, UUID projectId, AssignProjectMemberRequest request) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember workspaceManager = requireActiveWorkspaceMember(workspace, currentUser);
        Project project = findProjectInWorkspace(workspaceId, projectId);
        requireProjectMemberManager(workspaceManager, project, currentUser);

        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        workspaceId, request.userId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("User is not an active workspace member"));
        if (projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                projectId, request.userId(), MembershipStatus.ACTIVE).isPresent()) {
            throw new ConflictException("User is already assigned to this project");
        }
        requireActiveProject(project);

        ProjectMember existing = projectMemberRepository
                .findById(new ProjectMemberId(projectId, request.userId()))
                .orElse(null);
        ProjectMember membership;
        if (existing == null) {
            membership = ProjectMember.builder()
                    .id(new ProjectMemberId(projectId, request.userId()))
                    .project(project)
                    .user(workspaceMember.getUser())
                    .role(request.role())
                    .status(MembershipStatus.ACTIVE)
                    .joinedAt(Instant.now())
                    .build();
        } else {
            membership = existing;
            membership.setRole(request.role());
            membership.setStatus(MembershipStatus.ACTIVE);
            membership.setJoinedAt(Instant.now());
        }
        membership = projectMemberRepository.save(membership);
        recordActivity(currentUser, project, "PROJECT_MEMBER_ADDED", "PROJECT_MEMBER",
                membership.getId().getUserId(),
                "{\"role\":\"" + membership.getRole().name() + "\"}");
        if (!membership.getUser().getId().equals(currentUser.getId())) {
            notificationRepository.save(Notification.builder()
                    .user(membership.getUser())
                    .channel(NotificationChannel.IN_APP)
                    .status(NotificationStatus.PENDING)
                    .type("PROJECT_MEMBER_ADDED")
                    .title("Added to project")
                    .body("You were added to " + project.getName() + ".")
                    .referenceType("PROJECT")
                    .referenceId(project.getId())
                    .workspaceId(workspaceId)
                    .projectId(projectId)
                    .build());
        }
        return toMemberResponse(membership.getUser(), membership.getRole().name());
    }

    @Transactional
    public MemberResponse updateProjectMemberRole(
            UUID workspaceId, UUID projectId, UUID userId,
            UpdateProjectMemberRoleRequest request) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember workspaceManager = requireActiveWorkspaceMember(workspace, currentUser);
        Project project = findProjectInWorkspace(workspaceId, projectId);
        requireProjectMemberManager(workspaceManager, project, currentUser);
        requireActiveProject(project);
        ProjectMember target = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        projectId, userId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));
        target.setRole(request.role());
        target = projectMemberRepository.save(target);
        return toMemberResponse(target.getUser(), target.getRole().name());
    }

    @Transactional
    public void removeProjectMember(UUID workspaceId, UUID projectId, UUID userId) {
        User currentUser = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember workspaceManager = requireActiveWorkspaceMember(workspace, currentUser);
        Project project = findProjectInWorkspace(workspaceId, projectId);
        requireProjectMemberManager(workspaceManager, project, currentUser);
        requireActiveProject(project);
        ProjectMember target = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        projectId, userId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));
        projectMemberRepository.delete(target);
        recordActivity(currentUser, project, "PROJECT_MEMBER_REMOVED", "PROJECT_MEMBER",
                target.getUser().getId(), "{}");
    }

    private BigDecimal normalizeMoney(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private String activityDisplayName(User user) {
        String fullName = Stream.of(user.getFirstName(), user.getLastName())
                .filter(name -> name != null && !name.isBlank())
                .collect(java.util.stream.Collectors.joining(" "));
        if (!fullName.isBlank()) return fullName;
        if (user.getUsername() != null && !user.getUsername().isBlank()) return user.getUsername();
        return user.getEmail();
    }

    private Workspace findWorkspace(UUID workspaceId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));
        if (workspace.getArchivedAt() != null) {
            throw new ResourceNotFoundException("Workspace not found");
        }
        return workspace;
    }

    private WorkspaceMember requireActiveWorkspaceMember(Workspace workspace, User user) {
        return workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                        workspace.getId(), user.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));
    }

    private void requireWorkspaceMemberManager(WorkspaceMember membership) {
        if (membership.getRole() != WorkspaceRole.OWNER
                && membership.getRole() != WorkspaceRole.ADMIN) {
            throw new AccessDeniedException("Only workspace owners or administrators can manage workspace members");
        }
    }

    private Project findProjectInWorkspace(UUID workspaceId, UUID projectId) {
        return projectRepository.findById(projectId)
                .filter(project -> project.getWorkspace().getId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Project not found in this workspace"));
    }

    private void requireProjectMemberManager(
            WorkspaceMember workspaceMembership, Project project, User currentUser) {
        if (workspaceMembership.getRole() == WorkspaceRole.OWNER
                || workspaceMembership.getRole() == WorkspaceRole.ADMIN) {
            return;
        }
        ProjectMember projectMembership = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(
                        project.getId(), currentUser.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Project administrator access denied"));
        if (projectMembership.getRole() != ProjectRole.ADMIN
                && projectMembership.getRole() != ProjectRole.AGENCY_OWNER) {
            throw new AccessDeniedException("Project administrator access denied");
        }
    }

    private void requireActiveProject(Project project) {
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ConflictException("Archived projects cannot be changed");
        }
    }

    private MemberResponse toMemberResponse(User user, String role) {
        String fullName = Stream.of(user.getFirstName(), user.getLastName())
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .collect(java.util.stream.Collectors.joining(" "));
        if (fullName.isBlank()) {
            fullName = user.getUsername();
        }
        return new MemberResponse(
                user.getId(),
                fullName,
                user.getEmail(),
                role,
                user.getAvatarUrl(),
                user.getKeycloakId());
    }

    private String normalizeSlug(String suppliedSlug, String name) {
        String source = suppliedSlug == null || suppliedSlug.isBlank() ? name : suppliedSlug.trim();
        String folded = Normalizer.normalize(source, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd');
        String slug = folded.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+", "")
                .replaceAll("-+$", "");
        if (slug.isBlank()) {
            throw new IllegalArgumentException("Workspace slug must contain letters or digits");
        }
        if (slug.length() > MAX_SLUG_LENGTH) {
            slug = slug.substring(0, MAX_SLUG_LENGTH).replaceAll("-+$", "");
        }
        if (slug.isBlank()) {
            throw new IllegalArgumentException("Workspace slug must contain letters or digits");
        }
        return slug;
    }

    private WorkspaceResponse toWorkspaceResponse(
            Workspace workspace, WorkspaceRole currentUserRole) {
        return new WorkspaceResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getSlug(),
                workspace.getOwner().getId(),
                currentUserRole.name(),
                workspace.getCreatedAt(),
                workspace.getUpdatedAt());
    }

    private void recordActivity(User actor, Project project, String action,
                                String entityType, UUID entityId, String metadata) {
        activityLogRepository.save(ActivityLog.builder()
                .user(actor)
                .workspace(project.getWorkspace())
                .project(project)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .metadata(metadata)
                .build());
    }

}
