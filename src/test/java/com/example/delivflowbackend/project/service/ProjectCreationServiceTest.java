package com.example.delivflowbackend.project.service;

import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import com.example.delivflowbackend.deliverable.entity.DeliverableStatus;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.deliverable.repository.DeliverableRepository;
import com.example.delivflowbackend.project.dto.CreateProjectRequest;
import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.project.entity.Project;
import com.example.delivflowbackend.project.entity.ProjectMember;
import com.example.delivflowbackend.project.entity.ProjectRole;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.workspace.entity.MembershipStatus;
import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.WorkspaceMember;
import com.example.delivflowbackend.workspace.entity.WorkspaceMemberId;
import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectCreationServiceTest {
    @Mock private WorkspaceRepository workspaceRepository;
    @Mock private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private DeliverableRepository deliverableRepository;
    @Mock private ActivityLogRepository activityLogRepository;
    @Mock private CurrentUserService currentUserService;
    @InjectMocks private ProjectCreationService service;

    private User owner;
    private Workspace workspace;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setUsername("owner");

        workspace = Workspace.builder()
                .id(UUID.randomUUID())
                .name("Acme")
                .slug("acme")
                .owner(owner)
                .createdAt(Instant.now())
                .build();
    }

    @Test
    void ownerCreatesProjectWithAdminMembershipAndActivity() {
        Project saved = project("Website");
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), owner.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(membership(WorkspaceRole.OWNER)));
        when(projectRepository.save(any(Project.class))).thenReturn(saved);
        when(deliverableRepository.findByProjectIdOrderByCreatedAtDesc(saved.getId()))
                .thenReturn(List.of());

        ProjectResponse response = service.createProject(
                workspace.getId(), new CreateProjectRequest(" Website ", " Launch "));

        assertThat(response.name()).isEqualTo("Website");
        assertThat(response.description()).isEqualTo("Launch");
        ArgumentCaptor<ProjectMember> memberCaptor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository).save(memberCaptor.capture());
        assertThat(memberCaptor.getValue().getRole()).isEqualTo(ProjectRole.ADMIN);
        assertThat(memberCaptor.getValue().getStatus()).isEqualTo(MembershipStatus.ACTIVE);
        ArgumentCaptor<ActivityLog> activityCaptor = ArgumentCaptor.forClass(ActivityLog.class);
        verify(activityLogRepository).save(activityCaptor.capture());
        assertThat(activityCaptor.getValue().getAction()).isEqualTo("PROJECT_CREATED");
    }

    @Test
    void adminCannotCreateProject() {
        assertDeniedForRole(WorkspaceRole.ADMIN);
    }

    @Test
    void memberCannotCreateProject() {
        assertDeniedForRole(WorkspaceRole.MEMBER);
    }

    @Test
    void blankDescriptionIsStoredAsNull() {
        Project saved = project("Website");
        saved.setDescription(null);
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), owner.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(membership(WorkspaceRole.OWNER)));
        when(projectRepository.save(any(Project.class))).thenReturn(saved);
        when(deliverableRepository.findByProjectIdOrderByCreatedAtDesc(saved.getId()))
                .thenReturn(List.of());

        ProjectResponse response = service.createProject(
                workspace.getId(), new CreateProjectRequest("Website", "   "));

        assertThat(response.description()).isNull();
    }

    @Test
    void batchedProjectResponsesAggregateSubmittedDeliverablesOnce() {
        Project first = project("First");
        Project second = project("Second");
        when(deliverableRepository.summarizeSubmittedByProject(
                List.of(first.getId(), second.getId()),
                List.of(DeliverableStatus.DRAFT, DeliverableStatus.ARCHIVED)))
                .thenReturn(List.of(
                        new Object[]{first.getId(), DeliverableStatus.APPROVED, 2L},
                        new Object[]{first.getId(), DeliverableStatus.IN_REVIEW, 1L},
                        new Object[]{second.getId(), DeliverableStatus.CHANGES_REQUESTED, 1L}));

        List<ProjectResponse> responses =
                service.toProjectResponses(List.of(first, second));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).totalSubmittedDeliverables()).isEqualTo(3);
        assertThat(responses.get(0).approvedDeliverables()).isEqualTo(2);
        assertThat(responses.get(0).inReviewDeliverables()).isEqualTo(1);
        assertThat(responses.get(1).totalSubmittedDeliverables()).isEqualTo(1);
        assertThat(responses.get(1).changesRequestedDeliverables()).isEqualTo(1);
        verify(deliverableRepository).summarizeSubmittedByProject(
                List.of(first.getId(), second.getId()),
                List.of(DeliverableStatus.DRAFT, DeliverableStatus.ARCHIVED));
    }

    @Test
    void batchedProjectResponsesUseOneRepositoryCallForMultipleProjects() {
        List<Project> projects = java.util.stream.IntStream.range(0, 10)
                .mapToObj(index -> project("Project " + index))
                .toList();
        List<UUID> projectIds = projects.stream().map(Project::getId).toList();
        when(deliverableRepository.summarizeSubmittedByProject(
                projectIds,
                List.of(DeliverableStatus.DRAFT, DeliverableStatus.ARCHIVED)))
                .thenReturn(List.of());

        service.toProjectResponses(projects);

        verify(deliverableRepository, org.mockito.Mockito.times(1))
                .summarizeSubmittedByProject(
                        projectIds,
                        List.of(DeliverableStatus.DRAFT, DeliverableStatus.ARCHIVED));
        verify(deliverableRepository, org.mockito.Mockito.never())
                .findByProjectIdOrderByCreatedAtDesc(any(UUID.class));
    }

    private void assertDeniedForRole(WorkspaceRole role) {
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), owner.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(membership(role)));

        assertThatThrownBy(() -> service.createProject(
                workspace.getId(), new CreateProjectRequest("Website", null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    private WorkspaceMember membership(WorkspaceRole role) {
        return WorkspaceMember.builder()
                .id(new WorkspaceMemberId(workspace.getId(), owner.getId()))
                .workspace(workspace)
                .user(owner)
                .role(role)
                .status(MembershipStatus.ACTIVE)
                .build();
    }

    private Project project(String name) {
        return Project.builder()
                .id(UUID.randomUUID())
                .workspace(workspace)
                .name(name)
                .description("Launch")
                .createdBy(owner)
                .createdAt(Instant.now())
                .build();
    }
}
