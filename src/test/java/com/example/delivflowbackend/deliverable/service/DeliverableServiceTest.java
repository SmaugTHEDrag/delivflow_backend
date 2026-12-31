package com.example.delivflowbackend.deliverable.service;

import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.dto.CreateDeliverableRequest;
import com.example.delivflowbackend.deliverable.dto.DecisionRequest;
import com.example.delivflowbackend.deliverable.entity.*;
import com.example.delivflowbackend.deliverable.repository.*;
import com.example.delivflowbackend.project.entity.Project;
import com.example.delivflowbackend.project.entity.ProjectMember;
import com.example.delivflowbackend.project.entity.ProjectRole;
import com.example.delivflowbackend.project.entity.ProjectStatus;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.WorkspaceMember;
import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DeliverableServiceTest {
    @Mock CurrentUserService currentUserService;
    @Mock ProjectRepository projectRepository;
    @Mock ProjectMemberRepository projectMemberRepository;
    @Mock WorkspaceMemberRepository workspaceMemberRepository;
    @Mock DeliverableRepository deliverableRepository;
    @Mock DeliverableVersionRepository versionRepository;
    @Mock CommentRepository commentRepository;
    @Mock ApprovalRepository approvalRepository;
    @Mock ActivityLogRepository activityLogRepository;
    @Mock NotificationRepository notificationRepository;

    private DeliverableService service;
    private User agency;
    private User client;
    private Workspace workspace;
    private Project project;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new DeliverableService(currentUserService, projectRepository, projectMemberRepository,
                workspaceMemberRepository, deliverableRepository, versionRepository, commentRepository,
                approvalRepository, activityLogRepository, notificationRepository);

        agency = new User();
        agency.setId(UUID.randomUUID());
        agency.setUsername("agency");
        agency.setFirstName("Agency");
        agency.setLastName("User");
        client = new User();
        client.setId(UUID.randomUUID());
        client.setUsername("client");

        workspace = new Workspace();
        workspace.setId(UUID.randomUUID());
        project = Project.builder().id(UUID.randomUUID()).workspace(workspace)
                .name("Project").status(ProjectStatus.ACTIVE).createdBy(agency).build();

        when(currentUserService.getCurrentUser()).thenReturn(agency);
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                eq(workspace.getId()), eq(agency.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(WorkspaceMember.builder()
                        .role(WorkspaceRole.MEMBER).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                eq(project.getId()), eq(agency.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(agency).role(ProjectRole.AGENCY_MEMBER)
                        .status(MembershipStatus.ACTIVE).build()));
    }

    @Test
    void createRequiresDescriptionAndCreatesVersionOne() {
        when(deliverableRepository.save(any(Deliverable.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.save(any(DeliverableVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.example.delivflowbackend.deliverable.dto.DeliverableResponse deliverable =
                service.createDeliverable(workspace.getId(), project.getId(),
                new CreateDeliverableRequest("Homepage", "Desktop and mobile homepage", "https://example.com"));

        assertEquals("Homepage", deliverable.title());
        verify(versionRepository).save(argThat(version ->
                version.getVersionNo() == 1
                        && version.getStatus() == DeliverableVersionStatus.DRAFT));
    }

    @Test
    void retrySubmitDoesNotCreateDuplicateVersion() {
        Deliverable deliverable = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Logo").status(DeliverableStatus.IN_REVIEW)
                .createdBy(agency).build();
        DeliverableVersion version = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(deliverable).versionNo(1)
                .description("Logo files").status(DeliverableVersionStatus.IN_REVIEW)
                .submittedBy(agency).createdBy(agency).build();

        when(deliverableRepository.findByIdAndProjectId(deliverable.getId(), project.getId()))
                .thenReturn(Optional.of(deliverable));
        when(versionRepository.findTopByDeliverableIdOrderByVersionNoDesc(deliverable.getId()))
                .thenReturn(Optional.of(version));
        when(versionRepository.findByDeliverableIdOrderByVersionNoAsc(deliverable.getId()))
                .thenReturn(List.of(version));

        service.submitDeliverable(workspace.getId(), project.getId(), deliverable.getId());

        verify(versionRepository, never()).save(any(DeliverableVersion.class));
        verify(deliverableRepository, never()).save(any(Deliverable.class));
    }

    @Test
    void requestChangesRequiresReason() {
        Deliverable deliverable = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Logo").status(DeliverableStatus.IN_REVIEW)
                .createdBy(agency).build();
        DeliverableVersion version = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(deliverable).versionNo(1)
                .description("Logo files").status(DeliverableVersionStatus.IN_REVIEW)
                .submittedBy(agency).createdBy(agency).build();
        when(deliverableRepository.findByIdAndProjectId(deliverable.getId(), project.getId()))
                .thenReturn(Optional.of(deliverable));
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                eq(workspace.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(WorkspaceMember.builder().role(WorkspaceRole.MEMBER).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                eq(project.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(versionRepository.findByIdForUpdate(version.getId())).thenReturn(Optional.of(version));

        assertThrows(IllegalArgumentException.class, () ->
                service.decide(workspace.getId(), project.getId(), deliverable.getId(), version.getId(),
                        new com.example.delivflowbackend.deliverable.dto.DecisionRequest(
                                ApprovalDecision.REQUEST_CHANGES, "  ")));
    }

    @Test
    void staleDecisionIsRejected() {
        Deliverable deliverable = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Logo").status(DeliverableStatus.APPROVED)
                .createdBy(agency).build();
        DeliverableVersion version = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(deliverable).versionNo(1)
                .description("Logo files").status(DeliverableVersionStatus.APPROVED)
                .submittedBy(agency).createdBy(agency).build();
        when(deliverableRepository.findByIdAndProjectId(deliverable.getId(), project.getId()))
                .thenReturn(Optional.of(deliverable));
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                eq(workspace.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(WorkspaceMember.builder().role(WorkspaceRole.MEMBER).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                eq(project.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(versionRepository.findByIdForUpdate(version.getId())).thenReturn(Optional.of(version));

        assertThrows(com.example.delivflowbackend.common.exception.ConflictException.class, () ->
                service.decide(workspace.getId(), project.getId(), deliverable.getId(), version.getId(),
                        new com.example.delivflowbackend.deliverable.dto.DecisionRequest(
                                ApprovalDecision.APPROVE, null)));
    }

    @Test
    void clientListHidesDraftDeliverables() {
        Deliverable draft = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Private draft").status(DeliverableStatus.DRAFT)
                .createdBy(agency).build();
        Deliverable submitted = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Submitted").status(DeliverableStatus.IN_REVIEW)
                .createdBy(agency).build();

        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                eq(workspace.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(WorkspaceMember.builder().role(WorkspaceRole.MEMBER).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                eq(project.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(deliverableRepository.findByProjectIdOrderByCreatedAtDesc(project.getId()))
                .thenReturn(List.of(draft, submitted));
        when(versionRepository.findByDeliverableIdInOrderByVersionNoAsc(List.of(submitted.getId())))
                .thenReturn(List.of());

        List<com.example.delivflowbackend.deliverable.dto.DeliverableResponse> result =
                service.listDeliverables(workspace.getId(), project.getId());

        assertEquals(1, result.size());
        assertEquals("Submitted", result.get(0).title());
    }

    @Test
    void clientCannotDirectlyGetDraftDeliverable() {
        Deliverable draft = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Private draft").status(DeliverableStatus.DRAFT)
                .createdBy(agency).build();
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                eq(workspace.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(WorkspaceMember.builder().role(WorkspaceRole.MEMBER).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                eq(project.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(deliverableRepository.findByIdAndProjectId(draft.getId(), project.getId()))
                .thenReturn(Optional.of(draft));

        assertThrows(com.example.delivflowbackend.common.exception.ResourceNotFoundException.class,
                () -> service.getDeliverable(workspace.getId(), project.getId(), draft.getId()));
    }

    @Test
    void clientListAndDetailHideRevisionDraftVersionsButKeepSubmittedVersions() {
        Deliverable returned = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Returned work")
                .status(DeliverableStatus.CHANGES_REQUESTED).createdBy(agency).build();
        DeliverableVersion submitted = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(returned).versionNo(1)
                .description("Public submitted version").status(DeliverableVersionStatus.CHANGES_REQUESTED)
                .submittedBy(client).createdBy(agency).build();
        DeliverableVersion draftRevision = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(returned).versionNo(2)
                .description("Private revision draft").resourceUrl("https://private.example/revision")
                .status(DeliverableVersionStatus.DRAFT).createdBy(agency).build();

        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                eq(workspace.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(WorkspaceMember.builder().role(WorkspaceRole.MEMBER).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                eq(project.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(deliverableRepository.findByProjectIdOrderByCreatedAtDesc(project.getId()))
                .thenReturn(List.of(returned));
        when(deliverableRepository.findByIdAndProjectId(returned.getId(), project.getId()))
                .thenReturn(Optional.of(returned));
        when(versionRepository.findByDeliverableIdInOrderByVersionNoAsc(List.of(returned.getId())))
                .thenReturn(List.of(submitted, draftRevision));
        when(versionRepository.findByDeliverableIdOrderByVersionNoAsc(returned.getId()))
                .thenReturn(List.of(submitted, draftRevision));

        List<com.example.delivflowbackend.deliverable.dto.DeliverableResponse> listed =
                service.listDeliverables(workspace.getId(), project.getId());
        com.example.delivflowbackend.deliverable.dto.DeliverableResponse detail =
                service.getDeliverable(workspace.getId(), project.getId(), returned.getId());

        assertEquals(1, listed.get(0).versions().size());
        assertEquals("Public submitted version", listed.get(0).versions().get(0).description());
        assertEquals(1, detail.versions().size());
        assertFalse(detail.versions().stream()
                .anyMatch(version -> "Private revision draft".equals(version.description())
                        || "https://private.example/revision".equals(version.resourceUrl())));
    }

    @Test
    void returnedDeliverableCreatesOneDraftRevisionAndSubmitUsesIt() {
        Deliverable deliverable = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("Old title").status(DeliverableStatus.CHANGES_REQUESTED)
                .createdBy(agency).build();
        DeliverableVersion returned = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(deliverable).versionNo(1)
                .description("Old description").status(DeliverableVersionStatus.CHANGES_REQUESTED)
                .submittedBy(agency).createdBy(agency).build();
        when(deliverableRepository.findByIdAndProjectIdForUpdate(deliverable.getId(), project.getId()))
                .thenReturn(Optional.of(deliverable));
        when(deliverableRepository.findByIdAndProjectId(deliverable.getId(), project.getId()))
                .thenReturn(Optional.of(deliverable));
        when(versionRepository.findTopByDeliverableIdOrderByVersionNoDesc(deliverable.getId()))
                .thenReturn(Optional.of(returned));
        when(versionRepository.save(any(DeliverableVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.example.delivflowbackend.deliverable.dto.DeliverableResponse revision =
                service.updateDeliverable(workspace.getId(), project.getId(), deliverable.getId(),
                        new com.example.delivflowbackend.deliverable.dto.UpdateDeliverableRequest(
                                "Revised title", "Revised description", "https://example.com/revision"));

        assertEquals("Revised title", revision.title());
        verify(versionRepository).save(argThat(version ->
                version.getVersionNo() == 2
                        && version.getStatus() == DeliverableVersionStatus.DRAFT
                        && "Revised description".equals(version.getDescription())));
    }

    @Test
    void clientProjectActivityHidesInternalInvoiceAndPaymentEvents() {
        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                eq(workspace.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(WorkspaceMember.builder().role(WorkspaceRole.MEMBER).build()));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                eq(project.getId()), eq(client.getId()), eq(MembershipStatus.ACTIVE)))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(deliverableRepository.findByProjectIdOrderByCreatedAtDesc(project.getId()))
                .thenReturn(List.of());

        ActivityLog invoiceCreated = ActivityLog.builder()
                .id(UUID.randomUUID()).workspace(workspace).project(project)
                .action("INVOICE_CREATED").entityType("INVOICE").entityId(UUID.randomUUID()).build();
        ActivityLog invoiceIssued = ActivityLog.builder()
                .id(UUID.randomUUID()).workspace(workspace).project(project)
                .action("INVOICE_ISSUED").entityType("INVOICE").entityId(UUID.randomUUID()).build();
        ActivityLog paymentRecorded = ActivityLog.builder()
                .id(UUID.randomUUID()).workspace(workspace).project(project)
                .action("PAYMENT_RECORDED").entityType("INVOICE_PAYMENT").entityId(UUID.randomUUID()).build();
        ActivityLog submitted = ActivityLog.builder()
                .id(UUID.randomUUID()).workspace(workspace).project(project)
                .action("DELIVERABLE_SUBMITTED").entityType("DELIVERABLE").entityId(UUID.randomUUID()).build();
        when(activityLogRepository.findByProjectIdOrderByCreatedAtDesc(project.getId()))
                .thenReturn(List.of(invoiceCreated, invoiceIssued, paymentRecorded, submitted));

        var result = service.listActivity(workspace.getId(), project.getId());

        assertEquals(1, result.size());
        assertEquals("DELIVERABLE_SUBMITTED", result.get(0).action());
    }

    @Test
    void createCommentAndDecideRejectArchivedProjectAndArchivedWorkspace() {
        project.setStatus(ProjectStatus.ARCHIVED);
        assertThrows(ConflictException.class, () -> service.createComment(
                workspace.getId(), project.getId(), UUID.randomUUID(), UUID.randomUUID(),
                new com.example.delivflowbackend.deliverable.dto.CreateCommentRequest("Note", null)));
        assertThrows(ConflictException.class, () -> service.decide(
                workspace.getId(), project.getId(), UUID.randomUUID(), UUID.randomUUID(),
                new DecisionRequest(ApprovalDecision.APPROVE, null)));

        project.setStatus(ProjectStatus.ACTIVE);
        workspace.setArchivedAt(java.time.Instant.now());
        assertThrows(com.example.delivflowbackend.common.exception.ResourceNotFoundException.class,
                () -> service.createComment(
                        workspace.getId(), project.getId(), UUID.randomUUID(), UUID.randomUUID(),
                        new com.example.delivflowbackend.deliverable.dto.CreateCommentRequest("Note", null)));
        assertThrows(com.example.delivflowbackend.common.exception.ResourceNotFoundException.class,
                () -> service.decide(
                        workspace.getId(), project.getId(), UUID.randomUUID(), UUID.randomUUID(),
                        new DecisionRequest(ApprovalDecision.APPROVE, null)));
    }

    @Test
    void listDeliverablesBatchesVersionsAndApprovalsWithoutNPlusOneAndSupportsPagination() {
        Deliverable d1 = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("D1").status(DeliverableStatus.IN_REVIEW)
                .createdBy(agency).build();
        Deliverable d2 = Deliverable.builder()
                .id(UUID.randomUUID()).project(project).title("D2").status(DeliverableStatus.APPROVED)
                .createdBy(agency).build();
        DeliverableVersion v1 = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(d1).versionNo(1)
                .status(DeliverableVersionStatus.IN_REVIEW).createdBy(agency).build();
        DeliverableVersion v2 = DeliverableVersion.builder()
                .id(UUID.randomUUID()).deliverable(d2).versionNo(1)
                .status(DeliverableVersionStatus.APPROVED).createdBy(agency).build();

        when(deliverableRepository.findByProjectIdOrderByCreatedAtDesc(
                eq(project.getId()), eq(org.springframework.data.domain.PageRequest.of(0, 100))))
                .thenReturn(List.of(d1, d2));
        when(versionRepository.findByDeliverableIdInOrderByVersionNoAsc(List.of(d1.getId(), d2.getId())))
                .thenReturn(List.of(v1, v2));
        when(approvalRepository.findByVersionIdIn(List.of(v1.getId(), v2.getId())))
                .thenReturn(List.of());

        var result = service.listDeliverables(workspace.getId(), project.getId(), 0, 250);

        assertEquals(2, result.size());
        verify(versionRepository, times(1)).findByDeliverableIdInOrderByVersionNoAsc(List.of(d1.getId(), d2.getId()));
        verify(approvalRepository, times(1)).findByVersionIdIn(List.of(v1.getId(), v2.getId()));
        verify(versionRepository, never()).findByDeliverableIdOrderByVersionNoAsc(any());
        verify(approvalRepository, never()).findByVersionId(any());
    }

    @Test
    void markAllNotificationsReadUsesSingleBulkUpdate() {
        when(notificationRepository.markAllReadForUser(eq(agency.getId()), any(), eq(NotificationStatus.READ)))
                .thenReturn(5);

        service.markAllNotificationsRead();

        verify(notificationRepository).markAllReadForUser(eq(agency.getId()), any(), eq(NotificationStatus.READ));
        verify(notificationRepository, never()).findByUserIdOrderByCreatedAtDesc(any());
        verify(notificationRepository, never()).saveAll(any());
    }
}
