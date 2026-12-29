package com.example.delivflowbackend.deliverable.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.dto.*;
import com.example.delivflowbackend.deliverable.entity.*;
import com.example.delivflowbackend.deliverable.repository.*;
import com.example.delivflowbackend.notification.repository.NotificationPreferencesRepository;
import com.example.delivflowbackend.project.entity.*;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.WorkspaceMember;
import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeliverableService {
    private final CurrentUserService currentUserService;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final DeliverableRepository deliverableRepository;
    private final DeliverableVersionRepository versionRepository;
    private final CommentRepository commentRepository;
    private final ApprovalRepository approvalRepository;
    private final ActivityLogRepository activityLogRepository;
    private final NotificationRepository notificationRepository;
    @Autowired
    private NotificationPreferencesRepository notificationPreferencesRepository;

    @Transactional
    public DeliverableResponse createDeliverable(UUID workspaceId, UUID projectId, CreateDeliverableRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireAgencyManager(project, actor);
        requireActiveProject(project);

        Deliverable deliverable = Deliverable.builder()
                .project(project)
                .title(request.title().trim())
                .description(normalizeOptional(request.description()))
                .status(DeliverableStatus.DRAFT)
                .createdBy(actor)
                .build();
        deliverable = deliverableRepository.save(deliverable);

        DeliverableVersion version = DeliverableVersion.builder()
                .deliverable(deliverable)
                .versionNo(1)
                .description(request.description() == null ? "" : request.description().trim())
                .resourceUrl(normalizeOptional(request.resourceUrl()))
                .status(DeliverableVersionStatus.DRAFT)
                .createdBy(actor)
                .build();
        if (version.getDescription().isBlank()) {
            throw new IllegalArgumentException("A deliverable version description is required");
        }
        version = versionRepository.save(version);

        recordActivity(actor, project, "DELIVERABLE_CREATED", "DELIVERABLE",
                deliverable.getId(), "{\"title\":\"" + escapeJson(deliverable.getTitle()) + "\"}");
        return toDeliverableResponse(deliverable, List.of(version));
    }

    @Transactional
    public DeliverableResponse submitDeliverable(UUID workspaceId, UUID projectId, UUID deliverableId) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireAgencyManager(project, actor);
        requireActiveProject(project);
        Deliverable deliverable = findDeliverable(project, deliverableId);

        if (deliverable.getStatus() == DeliverableStatus.IN_REVIEW) {
            DeliverableVersion latest = versionRepository.findTopByDeliverableIdOrderByVersionNoDesc(deliverableId)
                    .orElseThrow(() -> new ConflictException("No deliverable version exists"));
            if (latest.getStatus() == DeliverableVersionStatus.IN_REVIEW) {
                return toDeliverableResponse(deliverable);
            }
        }
        if (deliverable.getStatus() != DeliverableStatus.DRAFT
                && deliverable.getStatus() != DeliverableStatus.CHANGES_REQUESTED) {
            throw new ConflictException("Only a draft or returned deliverable can be submitted");
        }

        DeliverableVersion version = versionRepository.findTopByDeliverableIdOrderByVersionNoDesc(deliverableId)
                .orElseThrow(() -> new ConflictException("No deliverable version exists"));
        if (deliverable.getStatus() == DeliverableStatus.CHANGES_REQUESTED
                && version.getStatus() == DeliverableVersionStatus.CHANGES_REQUESTED) {
            throw new ConflictException("Create a revised version before resubmitting");
        }
        boolean resubmission = deliverable.getStatus() == DeliverableStatus.CHANGES_REQUESTED;
        if (version.getStatus() != DeliverableVersionStatus.DRAFT) {
            throw new ConflictException("The latest version is not in draft state");
        }
        Instant now = Instant.now();
        version.setStatus(DeliverableVersionStatus.IN_REVIEW);
        version.setSubmittedBy(actor);
        version.setSubmittedAt(now);
        versionRepository.save(version);
        deliverable.setStatus(DeliverableStatus.IN_REVIEW);
        deliverableRepository.save(deliverable);

        recordActivity(actor, project,
                resubmission ? "DELIVERABLE_REVISION_RESUBMITTED" : "DELIVERABLE_SUBMITTED",
                "DELIVERABLE", deliverable.getId(),
                "{\"versionNo\":" + version.getVersionNo() + "}");
        notifyProjectMembers(project, actor, ProjectRole.CLIENT,
                resubmission ? "DELIVERABLE_REVISION_RESUBMITTED" : "DELIVERABLE_SUBMITTED",
                resubmission ? "Revised deliverable submitted" : "New deliverable submitted",
                deliverable.getTitle() + " is ready for review.", "DELIVERABLE", deliverable.getId());
        return toDeliverableResponse(deliverable);
    }

    @Transactional
    public DeliverableResponse updateDeliverable(UUID workspaceId, UUID projectId, UUID deliverableId,
                                                  UpdateDeliverableRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireAgencyManager(project, actor);
        requireActiveProject(project);
        Deliverable deliverable = deliverableRepository.findByIdAndProjectIdForUpdate(deliverableId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Deliverable not found"));

        String title = request.title().trim();
        String description = request.description() == null ? null : request.description().trim();
        if (title.isEmpty()) throw new IllegalArgumentException("A deliverable title is required");
        if (description == null || description.isEmpty()) {
            throw new IllegalArgumentException("A deliverable version description is required");
        }

        deliverable.setTitle(title);
        deliverable.setDescription(normalizeOptional(description));

        if (deliverable.getStatus() == DeliverableStatus.DRAFT) {
            DeliverableVersion latest = versionRepository.findTopByDeliverableIdOrderByVersionNoDesc(deliverableId)
                    .orElseThrow(() -> new ConflictException("No deliverable version exists"));
            if (latest.getStatus() != DeliverableVersionStatus.DRAFT) {
                throw new ConflictException("A submitted or reviewed version cannot be edited");
            }
            latest.setDescription(description);
            latest.setResourceUrl(normalizeOptional(request.resourceUrl()));
            versionRepository.save(latest);
            deliverableRepository.save(deliverable);
            recordActivity(actor, project, "DELIVERABLE_UPDATED", "DELIVERABLE",
                    deliverable.getId(), "{\"versionNo\":" + latest.getVersionNo() + "}");
            return toDeliverableResponse(deliverable);
        }

        if (deliverable.getStatus() == DeliverableStatus.CHANGES_REQUESTED) {
            DeliverableVersion latest = versionRepository.findTopByDeliverableIdOrderByVersionNoDesc(deliverableId)
                    .orElseThrow(() -> new ConflictException("No deliverable version exists"));

            if (latest.getStatus() == DeliverableVersionStatus.DRAFT) {
                latest.setDescription(description);
                latest.setResourceUrl(normalizeOptional(request.resourceUrl()));
                versionRepository.save(latest);
                deliverableRepository.save(deliverable);
                return toDeliverableResponse(deliverable);
            }
            if (latest.getStatus() != DeliverableVersionStatus.CHANGES_REQUESTED) {
                throw new ConflictException("The latest version cannot be revised");
            }

            DeliverableVersion revision = DeliverableVersion.builder()
                    .deliverable(deliverable)
                    .versionNo(latest.getVersionNo() + 1)
                    .description(description)
                    .resourceUrl(normalizeOptional(request.resourceUrl()))
                    .status(DeliverableVersionStatus.DRAFT)
                    .createdBy(actor)
                    .build();
            revision = versionRepository.save(revision);
            deliverableRepository.save(deliverable);
            recordActivity(actor, project, "DELIVERABLE_REVISION_CREATED", "DELIVERABLE",
                    deliverable.getId(), "{\"versionNo\":" + revision.getVersionNo() + "}");
            return toDeliverableResponse(deliverable);
        }

        throw new ConflictException("Only draft or returned deliverables can be updated");
    }

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 100;

    @Transactional(readOnly = true)
    public List<DeliverableResponse> listDeliverables(UUID workspaceId, UUID projectId) {
        return listDeliverables(workspaceId, projectId, null, null);
    }

    @Transactional(readOnly = true)
    public List<DeliverableResponse> listDeliverables(
            UUID workspaceId, UUID projectId, Integer page, Integer size) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        boolean clientActor = isClientActor(project, actor);
        List<Deliverable> raw;
        if (page == null && size == null) {
            raw = deliverableRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
        } else if (clientActor) {
            raw = deliverableRepository.findByProjectIdAndStatusNotOrderByCreatedAtDesc(
                    projectId, DeliverableStatus.DRAFT, toPageRequest(page, size));
        } else {
            raw = deliverableRepository.findByProjectIdOrderByCreatedAtDesc(
                    projectId, toPageRequest(page, size));
        }
        List<Deliverable> visible = raw.stream()
                .filter(deliverable -> !clientActor || deliverable.getStatus() != DeliverableStatus.DRAFT)
                .toList();
        if (visible.isEmpty()) {
            return List.of();
        }

        List<UUID> deliverableIds = visible.stream().map(Deliverable::getId).toList();
        List<DeliverableVersion> allVersions =
                versionRepository.findByDeliverableIdInOrderByVersionNoAsc(deliverableIds);
        List<DeliverableVersion> visibleVersions = allVersions.stream()
                .filter(version -> !clientActor || version.getStatus() != DeliverableVersionStatus.DRAFT)
                .toList();
        java.util.Map<UUID, Approval> approvalsByVersionId = visibleVersions.isEmpty()
                ? java.util.Collections.emptyMap()
                : approvalRepository.findByVersionIdIn(
                                visibleVersions.stream().map(DeliverableVersion::getId).toList()).stream()
                        .collect(java.util.stream.Collectors.toMap(
                                approval -> approval.getVersion().getId(),
                                java.util.function.Function.identity(),
                                (first, second) -> first));
        java.util.Map<UUID, List<DeliverableVersion>> versionsByDeliverableId = visibleVersions.stream()
                .collect(java.util.stream.Collectors.groupingBy(version -> version.getDeliverable().getId()));

        return visible.stream()
                .map(deliverable -> {
                    List<DeliverableVersionResponse> versionResponses = versionsByDeliverableId
                            .getOrDefault(deliverable.getId(), List.of()).stream()
                            .map(version -> toVersionResponse(version, approvalsByVersionId.get(version.getId())))
                            .toList();
                    return new DeliverableResponse(
                            deliverable.getId(),
                            deliverable.getProject().getId(),
                            deliverable.getTitle(),
                            deliverable.getDescription(),
                            deliverable.getStatus().name(),
                            deliverable.getCreatedBy().getId(),
                            deliverable.getCreatedAt(),
                            deliverable.getUpdatedAt(),
                            versionResponses);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public DeliverableResponse getDeliverable(UUID workspaceId, UUID projectId, UUID deliverableId) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        Deliverable deliverable = findDeliverable(project, deliverableId);
        if (isClientActor(project, actor) && deliverable.getStatus() == DeliverableStatus.DRAFT) {
            throw new ResourceNotFoundException("Deliverable not found");
        }
        return toDeliverableResponse(deliverable, project, actor);
    }

    @Transactional
    public CommentResponse createComment(UUID workspaceId, UUID projectId, UUID deliverableId,
                                         UUID versionId, CreateCommentRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireActiveProject(project);
        Deliverable deliverable = findDeliverable(project, deliverableId);
        if (isClientActor(project, actor)
                && deliverable.getStatus() == DeliverableStatus.DRAFT) {
            throw new ResourceNotFoundException("Deliverable not found");
        }
        DeliverableVersion version = findVersion(deliverable, versionId);
        if (isClientActor(project, actor)
                && version.getStatus() == DeliverableVersionStatus.DRAFT) {
            throw new ResourceNotFoundException("Deliverable version not found");
        }
        if (version.getStatus() != DeliverableVersionStatus.IN_REVIEW) {
            throw new ConflictException("Comments can only be added while a version is in review");
        }

        Comment parent = null;
        if (request.parentCommentId() != null) {
            parent = commentRepository.findById(request.parentCommentId())
                    .filter(c -> c.getVersion().getId().equals(versionId))
                    .filter(c -> c.getDeletedAt() == null)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent comment not found"));
        }
        Comment comment = Comment.builder()
                .version(version)
                .user(actor)
                .parent(parent)
                .content(request.content().trim())
                .build();
        comment = commentRepository.save(comment);

        recordActivity(actor, project, "DELIVERABLE_COMMENTED", "COMMENT",
                comment.getId(), "{\"deliverableId\":\"" + deliverableId + "\"}");
        if (isClientActor(project, actor)) {
            notifyProjectMembers(project, actor, null,
                    "DELIVERABLE_COMMENTED", "New client comment",
                    "A client commented on " + deliverable.getTitle() + ".", "DELIVERABLE",
                    deliverable.getId(), true);
        } else {
            notifyProjectMembers(project, actor, ProjectRole.CLIENT,
                    "DELIVERABLE_COMMENTED", "New agency comment",
                    "An agency member commented on " + deliverable.getTitle() + ".", "DELIVERABLE",
                    deliverable.getId());
        }
        return toCommentResponse(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> listComments(UUID workspaceId, UUID projectId, UUID deliverableId,
                                              UUID versionId) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        Deliverable deliverable = findDeliverable(project, deliverableId);
        if (isClientActor(project, actor)
                && deliverable.getStatus() == DeliverableStatus.DRAFT) {
            throw new ResourceNotFoundException("Deliverable not found");
        }
        DeliverableVersion version = findVersion(deliverable, versionId);
        if (isClientActor(project, actor)
                && version.getStatus() == DeliverableVersionStatus.DRAFT) {
            throw new ResourceNotFoundException("Deliverable version not found");
        }
        return commentRepository.findByVersionIdAndDeletedAtIsNullOrderByCreatedAtAsc(versionId).stream()
                .map(this::toCommentResponse)
                .toList();
    }

    @Transactional
    public DeliverableResponse decide(UUID workspaceId, UUID projectId, UUID deliverableId,
                                      UUID versionId, DecisionRequest request) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        requireActiveProject(project);
        requireAuthorizedClient(project, actor);
        Deliverable deliverable = findDeliverable(project, deliverableId);
        if (deliverable.getStatus() == DeliverableStatus.DRAFT) {
            throw new ResourceNotFoundException("Deliverable not found");
        }
        DeliverableVersion version = versionRepository.findByIdForUpdate(versionId)
                .filter(v -> v.getDeliverable().getId().equals(deliverableId))
                .orElseThrow(() -> new ResourceNotFoundException("Deliverable version not found"));

        if (approvalRepository.findByVersionId(versionId).isPresent()) {
            throw new ConflictException("This version already has a final decision");
        }
        if (version.getStatus() != DeliverableVersionStatus.IN_REVIEW
                || deliverable.getStatus() != DeliverableStatus.IN_REVIEW) {
            throw new ConflictException("Stale decision: the version is no longer in review");
        }
        if (request.decision() == ApprovalDecision.REQUEST_CHANGES
                && (request.reason() == null || request.reason().isBlank())) {
            throw new IllegalArgumentException("A change reason is required");
        }

        Approval approval;
        try {
            approval = approvalRepository.save(Approval.builder()
                    .version(version)
                    .decidedBy(actor)
                    .decision(request.decision())
                    .reason(request.decision() == ApprovalDecision.REQUEST_CHANGES
                            ? request.reason().trim() : null)
                    .build());
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Concurrent decision rejected: this version already has a final decision");
        }

        if (request.decision() == ApprovalDecision.APPROVE) {
            version.setStatus(DeliverableVersionStatus.APPROVED);
            deliverable.setStatus(DeliverableStatus.APPROVED);
            recordActivity(actor, project, "DELIVERABLE_APPROVED", "DELIVERABLE",
                    deliverable.getId(), "{\"versionNo\":" + version.getVersionNo() + "}");
            notifyProjectMembers(project, actor, null,
                    "DELIVERABLE_APPROVED", "Deliverable approved",
                    deliverable.getTitle() + " was approved.", "DELIVERABLE", deliverable.getId(),
                    true);
        } else {
            version.setStatus(DeliverableVersionStatus.CHANGES_REQUESTED);
            deliverable.setStatus(DeliverableStatus.CHANGES_REQUESTED);
            recordActivity(actor, project, "DELIVERABLE_CHANGES_REQUESTED", "DELIVERABLE",
                    deliverable.getId(), "{\"versionNo\":" + version.getVersionNo()
                            + ",\"reason\":\"" + escapeJson(request.reason().trim()) + "\"}");
            notifyProjectMembers(project, actor, null,
                    "DELIVERABLE_CHANGES_REQUESTED", "Changes requested",
                    deliverable.getTitle() + " requires changes.", "DELIVERABLE", deliverable.getId(),
                    true);
        }
        versionRepository.save(version);
        deliverableRepository.save(deliverable);
        return toDeliverableResponse(deliverable);
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> listActivity(UUID workspaceId, UUID projectId) {
        return listActivity(workspaceId, projectId, null, null);
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> listActivity(
            UUID workspaceId, UUID projectId, Integer page, Integer size) {
        User actor = currentUserService.getCurrentUser();
        Project project = requireProjectAccess(workspaceId, projectId, actor);
        boolean clientActor = isClientActor(project, actor);
        java.util.Set<UUID> draftDeliverableIds = java.util.Collections.emptySet();
        if (clientActor) {
            draftDeliverableIds = deliverableRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
                    .filter(deliverable -> deliverable.getStatus() == DeliverableStatus.DRAFT)
                    .map(Deliverable::getId)
                    .collect(java.util.stream.Collectors.toSet());
        }
        java.util.Set<UUID> hiddenDraftIds = draftDeliverableIds;
        List<ActivityLog> logs = (page == null && size == null)
                ? activityLogRepository.findByProjectIdOrderByCreatedAtDesc(projectId)
                : activityLogRepository.findByProjectIdOrderByCreatedAtDesc(projectId, toPageRequest(page, size));
        return logs.stream()
                .filter(activity -> !clientActor
                        || (!isClientHiddenActivity(activity)
                        && !isPrivateRevisionActivity(project, activity)
                        && !("DELIVERABLE".equals(activity.getEntityType())
                        && activity.getEntityId() != null
                        && hiddenDraftIds.contains(activity.getEntityId()))))
                .map(activity -> new ActivityResponse(
                        activity.getId(),
                        activity.getUser() == null ? null : activity.getUser().getId(),
                        activity.getUser() == null ? null : displayName(activity.getUser()),
                        activity.getUser() == null ? null : activity.getUser().getAvatarUrl(),
                        activity.getAction(),
                        activity.getEntityType(),
                        activity.getEntityId(),
                        activity.getMetadata(),
                        activity.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listNotifications() {
        return listNotifications(null, null);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listNotifications(Integer page, Integer size) {
        User actor = currentUserService.getCurrentUser();
        List<Notification> notifications = (page == null && size == null)
                ? notificationRepository.findByUserIdOrderByCreatedAtDesc(actor.getId())
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(actor.getId(), toPageRequest(page, size));
        return notifications.stream()
                .map(this::toNotificationResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public NotificationSummary notificationSummary() {
        User actor = currentUserService.getCurrentUser();
        long unread = notificationRepository.countByUserIdAndReadAtIsNull(actor.getId());
        return new NotificationSummary(unread);
    }

    @Transactional
    public NotificationResponse markNotificationRead(UUID notificationId) {
        User actor = currentUserService.getCurrentUser();
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notification.setStatus(NotificationStatus.READ);
            notificationRepository.save(notification);
        }
        return toNotificationResponse(notification);
    }

    @Transactional
    public void markAllNotificationsRead() {
        User actor = currentUserService.getCurrentUser();
        notificationRepository.markAllReadForUser(actor.getId(), Instant.now(), NotificationStatus.READ);
    }

    private org.springframework.data.domain.PageRequest toPageRequest(Integer page, Integer size) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        return org.springframework.data.domain.PageRequest.of(safePage, safeSize);
    }

    public record NotificationSummary(long unreadCount) {}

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

    private Project requireProjectAccess(UUID workspaceId, UUID projectId, User actor) {
        Workspace workspace = projectRepository.findById(projectId)
                .map(Project::getWorkspace)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!workspace.getId().equals(workspaceId) || workspace.getArchivedAt() != null) {
            throw new ResourceNotFoundException("Project not found in this workspace");
        }
        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(workspaceId, actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));

        if (workspaceMember.getRole() == WorkspaceRole.OWNER || workspaceMember.getRole() == WorkspaceRole.ADMIN) {
            return projectRepository.findById(projectId).orElseThrow();
        }
        projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                        projectId, actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Project access denied"));
        return projectRepository.findById(projectId).orElseThrow();
    }

    private void requireAgencyManager(Project project, User actor) {
        WorkspaceMember wm = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        project.getWorkspace().getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Workspace access denied"));
        if (wm.getRole() == WorkspaceRole.OWNER || wm.getRole() == WorkspaceRole.ADMIN) return;
        ProjectMember pm = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(project.getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Agency access denied"));
        if (pm.getRole() == ProjectRole.ADMIN
                || pm.getRole() == ProjectRole.AGENCY_OWNER
                || pm.getRole() == ProjectRole.AGENCY_MEMBER
                || pm.getRole() == ProjectRole.MEMBER) return;
        throw new AccessDeniedException("Agency access denied");
    }

    private void requireAuthorizedClient(Project project, User actor) {
        ProjectMember pm = projectMemberRepository
                .findByIdProjectIdAndIdUserIdAndStatus(project.getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Only an authorized client can make a decision"));
        if (pm.getRole() != ProjectRole.CLIENT) {
            throw new AccessDeniedException("Only an authorized client can make a decision");
        }
    }

    private boolean isClientActor(Project project, User actor) {
        WorkspaceMember workspaceMember = workspaceMemberRepository
                .findByIdWorkspaceIdAndIdUserIdAndStatus(
                        project.getWorkspace().getId(), actor.getId(), MembershipStatus.ACTIVE)
                .orElse(null);
        if (workspaceMember != null
                && (workspaceMember.getRole() == WorkspaceRole.OWNER
                || workspaceMember.getRole() == WorkspaceRole.ADMIN)) {
            return false;
        }
        return projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                        project.getId(), actor.getId(), MembershipStatus.ACTIVE)
                .map(member -> member.getRole() == ProjectRole.CLIENT)
                .orElse(false);
    }

    private void requireActiveProject(Project project) {
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ConflictException("Archived projects cannot be changed");
        }
    }

    private Deliverable findDeliverable(Project project, UUID deliverableId) {
        return deliverableRepository.findByIdAndProjectId(deliverableId, project.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Deliverable not found"));
    }

    private boolean isPrivateRevisionActivity(Project project, ActivityLog activity) {
        if (!"DELIVERABLE_UPDATED".equals(activity.getAction())
                || !"DELIVERABLE".equals(activity.getEntityType())
                || activity.getEntityId() == null) {
            return false;
        }
        return deliverableRepository.findByIdAndProjectId(activity.getEntityId(), project.getId())
                .filter(deliverable -> deliverable.getStatus() == DeliverableStatus.CHANGES_REQUESTED)
                .flatMap(deliverable -> versionRepository
                        .findTopByDeliverableIdOrderByVersionNoDesc(deliverable.getId()))
                .filter(version -> version.getStatus() == DeliverableVersionStatus.DRAFT)
                .isPresent();
    }

    private DeliverableVersion findVersion(Deliverable deliverable, UUID versionId) {
        return versionRepository.findById(versionId)
                .filter(v -> v.getDeliverable().getId().equals(deliverable.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Deliverable version not found"));
    }

    private void recordActivity(User actor, Project project, String action, String entityType,
                                UUID entityId, String metadata) {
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

    private boolean shouldSend(UUID userId, String type) {
        if (notificationPreferencesRepository == null) return true;
        com.example.delivflowbackend.notification.entity.NotificationPreferences preferences =
                notificationPreferencesRepository.findById(userId).orElse(null);
        if (preferences == null) return true;
        if (type.contains("DELIVERABLE")) return preferences.isDeliverableUpdates();
        if (type.contains("COMMENT") || type.contains("APPROVAL") || type.contains("REVIEW")) {
            return preferences.isClientReviews();
        }
        if (type.contains("PROJECT")) return preferences.isProjectActivity();
        if (type.contains("INVOICE") || type.contains("PAYMENT")) return preferences.isInvoiceUpdates();
        if (type.contains("WORKSPACE")) return preferences.isWorkspaceActivity();
        return true;
    }

    private void notifyProjectMembers(Project project, User actor, ProjectRole exactRole,
                                      String type, String title, String body,
                                      String referenceType, UUID referenceId) {
        notifyProjectMembers(project, actor, exactRole, type, title, body, referenceType, referenceId, false);
    }

    private void notifyProjectMembers(Project project, User actor, ProjectRole exactRole,
                                      String type, String title, String body,
                                      String referenceType, UUID referenceId, boolean agencyRecipients) {
        java.util.Set<UUID> notified = new java.util.HashSet<>();
        for (ProjectMember member : projectMemberRepository.findByIdProjectIdAndStatusOrderByCreatedAtAsc(
                project.getId(), MembershipStatus.ACTIVE)) {
            if (member.getUser().getId().equals(actor.getId())) continue;
            boolean recipient = exactRole != null
                    ? member.getRole() == exactRole
                    : agencyRecipients && isAgencyRole(member.getRole());
            if (recipient) {
                notified.add(member.getUser().getId());
                if (shouldSend(member.getUser().getId(), type)) {
                    notificationRepository.save(Notification.builder()
                            .user(member.getUser())
                            .channel(NotificationChannel.IN_APP)
                            .status(NotificationStatus.PENDING)
                            .type(type)
                            .title(title)
                            .body(body)
                            .referenceType(referenceType)
                            .referenceId(referenceId)
                            .workspaceId(project.getWorkspace().getId())
                            .projectId(project.getId())
                            .build());
                }
            }
        }
        if (agencyRecipients) {
            for (WorkspaceMember member : workspaceMemberRepository
                    .findByIdWorkspaceIdAndStatusOrderByCreatedAtAsc(
                            project.getWorkspace().getId(), MembershipStatus.ACTIVE)) {
                if (member.getUser().getId().equals(actor.getId())
                        || notified.contains(member.getUser().getId())) continue;
                if (member.getRole() == WorkspaceRole.OWNER || member.getRole() == WorkspaceRole.ADMIN) {
                    notified.add(member.getUser().getId());
                    if (shouldSend(member.getUser().getId(), type)) {
                        notificationRepository.save(Notification.builder()
                                .user(member.getUser())
                                .channel(NotificationChannel.IN_APP)
                                .status(NotificationStatus.PENDING)
                                .type(type)
                                .title(title)
                                .body(body)
                                .referenceType(referenceType)
                                .referenceId(referenceId)
                                .workspaceId(project.getWorkspace().getId())
                                .projectId(project.getId())
                                .build());
                    }
                }
            }
        }
    }

    private boolean isAgencyRole(ProjectRole role) {
        return role == ProjectRole.ADMIN
                || role == ProjectRole.MEMBER
                || role == ProjectRole.AGENCY_OWNER
                || role == ProjectRole.AGENCY_MEMBER;
    }

    private DeliverableResponse toDeliverableResponse(Deliverable deliverable) {
        List<DeliverableVersionResponse> versions = versionRepository
                .findByDeliverableIdOrderByVersionNoAsc(deliverable.getId()).stream()
                .map(this::toVersionResponse)
                .toList();
        return new DeliverableResponse(deliverable.getId(), deliverable.getProject().getId(),
                deliverable.getTitle(), deliverable.getDescription(), deliverable.getStatus().name(),
                deliverable.getCreatedBy().getId(), deliverable.getCreatedAt(), deliverable.getUpdatedAt(), versions);
    }

    private DeliverableResponse toDeliverableResponse(
            Deliverable deliverable, Project project, User actor) {
        List<DeliverableVersionResponse> versions = versionRepository
                .findByDeliverableIdOrderByVersionNoAsc(deliverable.getId()).stream()
                .filter(version -> !isClientActor(project, actor)
                        || version.getStatus() != DeliverableVersionStatus.DRAFT)
                .map(this::toVersionResponse)
                .toList();
        return new DeliverableResponse(deliverable.getId(), deliverable.getProject().getId(),
                deliverable.getTitle(), deliverable.getDescription(), deliverable.getStatus().name(),
                deliverable.getCreatedBy().getId(), deliverable.getCreatedAt(), deliverable.getUpdatedAt(), versions);
    }

    private DeliverableResponse toDeliverableResponse(Deliverable deliverable, List<DeliverableVersion> supplied) {
        return new DeliverableResponse(deliverable.getId(), deliverable.getProject().getId(),
                deliverable.getTitle(), deliverable.getDescription(), deliverable.getStatus().name(),
                deliverable.getCreatedBy().getId(), deliverable.getCreatedAt(), deliverable.getUpdatedAt(),
                supplied.stream().map(this::toVersionResponse).toList());
    }

    private DeliverableVersionResponse toVersionResponse(DeliverableVersion version) {
        Approval approval = approvalRepository.findByVersionId(version.getId()).orElse(null);
        return toVersionResponse(version, approval);
    }

    private DeliverableVersionResponse toVersionResponse(DeliverableVersion version, Approval approval) {
        ApprovalResponse approvalResponse = approval == null ? null : new ApprovalResponse(
                approval.getId(), approval.getDecidedBy().getId(), approval.getDecision().name(),
                approval.getReason(), approval.getDecidedAt());
        return new DeliverableVersionResponse(version.getId(), version.getVersionNo(),
                version.getDescription(), version.getResourceUrl(), version.getStatus().name(),
                version.getSubmittedBy() == null ? null : version.getSubmittedBy().getId(),
                version.getSubmittedAt(), version.getCreatedBy().getId(),
                version.getCreatedAt(), approvalResponse);
    }

    private CommentResponse toCommentResponse(Comment comment) {
        return new CommentResponse(comment.getId(), comment.getVersion().getId(),
                comment.getUser().getId(), displayName(comment.getUser()),
                comment.getParent() == null ? null : comment.getParent().getId(),
                comment.getContent(), comment.getCreatedAt(), comment.getUpdatedAt());
    }

    private NotificationResponse toNotificationResponse(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getType(),
                notification.getTitle(), notification.getBody(), notification.getReferenceType(),
                notification.getReferenceId(), notification.getWorkspaceId(), notification.getProjectId(),
                notification.getReadAt() == null,
                notification.getCreatedAt(), notification.getReadAt());
    }

    private String displayName(User user) {
        String name = ((user.getFirstName() == null ? "" : user.getFirstName().trim())
                + " " + (user.getLastName() == null ? "" : user.getLastName().trim())).trim();
        return name.isBlank() ? user.getUsername() : name;
    }

    private String normalizeOptional(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
