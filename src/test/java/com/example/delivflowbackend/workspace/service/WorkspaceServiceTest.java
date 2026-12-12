package com.example.delivflowbackend.workspace.service;

import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.project.dto.CreateProjectRequest;
import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.project.entity.*;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.deliverable.repository.DeliverableRepository;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.deliverable.repository.NotificationRepository;
import com.example.delivflowbackend.user.repository.IUserRepository;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.workspace.dto.CreateWorkspaceRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceResponse;
import com.example.delivflowbackend.workspace.entity.*;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkspaceServiceTest {
    @Mock private WorkspaceRepository workspaceRepository;
    @Mock private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private IUserRepository userRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private DeliverableRepository deliverableRepository;
    @Mock private ActivityLogRepository activityLogRepository;
    @Mock private NotificationRepository notificationRepository;
    @InjectMocks private WorkspaceService service;

    private User user;
    private Workspace workspace;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setKeycloakId("subject");
        user.setEmail("owner@example.com");
        user.setUsername("owner");
        user.setEmailVerified(true);

        workspace = Workspace.builder()
                .id(UUID.randomUUID())
                .name("Acme")
                .slug("acme")
                .owner(user)
                .createdAt(Instant.now())
                .build();
    }

    @Test
    void workspaceCreationCreatesOwnerMembershipTransactionally() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlug("acme")).thenReturn(false);
        when(workspaceRepository.save(any(Workspace.class))).thenReturn(workspace);

        WorkspaceResponse response = service.createWorkspace(
                new CreateWorkspaceRequest(" Acme ", "acme"));

        assertThat(response.ownerUserId()).isEqualTo(user.getId());
        ArgumentCaptor<WorkspaceMember> captor = ArgumentCaptor.forClass(WorkspaceMember.class);
        verify(workspaceMemberRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(WorkspaceRole.OWNER);
        assertThat(captor.getValue().getStatus()).isEqualTo(MembershipStatus.ACTIVE);
    }

    @Test
    void workspaceListAndDetailRequireActiveMembership() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findActiveWorkspacesForUser(user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(List.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        assertThat(service.listWorkspaces()).hasSize(1);

        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        assertThat(service.getWorkspace(workspace.getId()).id()).isEqualTo(workspace.getId());
    }

    @Test
    void workspaceDetailRejectsUserWithoutActiveMembership() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getWorkspace(workspace.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void nonOwnerCannotCreateProject() {
        WorkspaceMember member = ownerMembership();
        member.setRole(WorkspaceRole.MEMBER);
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member));

        assertThatThrownBy(() -> service.createProject(
                workspace.getId(), new CreateProjectRequest("Website", "Launch")))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(projectRepository, projectMemberRepository);
    }

    @Test
    void ownerCreatesProjectAndAgencyOwnerMembership() {
        Project project = projectFor("Website");
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(projectRepository.save(any(Project.class))).thenReturn(project);

        ProjectResponse response = service.createProject(
                workspace.getId(), new CreateProjectRequest("Website", "Launch"));

        assertThat(response.name()).isEqualTo("Website");
        ArgumentCaptor<ProjectMember> captor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(ProjectRole.ADMIN);
        assertThat(captor.getValue().getStatus()).isEqualTo(MembershipStatus.ACTIVE);
    }

    @Test
    void workspaceMemberAndClientOnlySeeAssignedProjects() {
        Project assigned = projectFor("Assigned");
        WorkspaceMember member = ownerMembership();
        member.setRole(WorkspaceRole.MEMBER);

        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member));
        when(projectRepository.findActiveAssignedProjects(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(List.of(assigned));

        assertThat(service.listProjects(workspace.getId()))
                .extracting(ProjectResponse::name)
                .containsExactly("Assigned");
        verify(projectRepository, never()).findByWorkspaceIdOrderByCreatedAtAsc(any());
    }

    @Test
    void workspaceAdminCanListAllProjectsTheyCanManage() {
        Project project = projectFor("Managed");
        WorkspaceMember admin = ownerMembership();
        admin.setRole(WorkspaceRole.ADMIN);

        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(admin));
        when(projectRepository.findByWorkspaceIdOrderByCreatedAtAsc(workspace.getId()))
                .thenReturn(List.of(project));

        assertThat(service.listProjects(workspace.getId()))
                .extracting(ProjectResponse::name)
                .containsExactly("Managed");
        verify(projectRepository, never()).findActiveAssignedProjects(
                any(), any(), any());
    }

    @Test
    void crossWorkspaceAccessIsRejected() {
        UUID otherWorkspaceId = UUID.randomUUID();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(otherWorkspaceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listProjects(otherWorkspaceId))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(projectRepository);
    }

    @Test
    void workspaceOwnerCannotBeRemovedOrDemoted() {
        WorkspaceMember owner = ownerMembership();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.removeWorkspaceMember(workspace.getId(), user.getId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateWorkspaceMemberRole(
                workspace.getId(), user.getId(),
                new com.example.delivflowbackend.workspace.dto.UpdateWorkspaceMemberRoleRequest(
                        WorkspaceRole.MEMBER)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void duplicateWorkspaceMembershipIsRejected() {
        User target = new User();
        target.setId(UUID.randomUUID());
        target.setKeycloakId("target-subject");
        target.setEmail("member@example.com");
        target.setUsername("member");

        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(userRepository.findByEmail("member@example.com")).thenReturn(Optional.of(target));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), target.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));

        assertThatThrownBy(() -> service.addWorkspaceMember(
                workspace.getId(),
                new com.example.delivflowbackend.workspace.dto.AddWorkspaceMemberRequest(
                        " member@example.com ", WorkspaceRole.MEMBER)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void projectAssignmentRequiresExistingWorkspaceMembership() {
        Project project = projectFor("Website");
        UUID outsideUserId = UUID.randomUUID();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), outsideUserId, MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assignProjectMember(
                workspace.getId(), project.getId(),
                new com.example.delivflowbackend.project.dto.AssignProjectMemberRequest(
                        outsideUserId, ProjectRole.MEMBER)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(projectMemberRepository);
    }

    @Test
    void ownerCanUpdateWorkspaceNameAndSlug() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(workspaceRepository.save(any(Workspace.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(workspaceRepository.existsBySlugAndIdNot("acme-studio", workspace.getId()))
                .thenReturn(false);

        WorkspaceResponse response = service.updateWorkspace(
                workspace.getId(),
                new com.example.delivflowbackend.workspace.dto.UpdateWorkspaceRequest(
                        "Acme Studio", "acme-studio"));

        assertThat(response.name()).isEqualTo("Acme Studio");
        assertThat(response.slug()).isEqualTo("acme-studio");
    }

    @Test
    void duplicateWorkspaceSlugReturnsConflict() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(workspaceRepository.existsBySlugAndIdNot("other-workspace", workspace.getId()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.updateWorkspace(
                workspace.getId(),
                new com.example.delivflowbackend.workspace.dto.UpdateWorkspaceRequest(
                        null, "other-workspace")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void onlyWorkspaceOwnerCanArchiveWorkspace() {
        WorkspaceMember admin = ownerMembership();
        admin.setRole(WorkspaceRole.ADMIN);
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.archiveWorkspace(workspace.getId()))
                .isInstanceOf(AccessDeniedException.class);
        verify(workspaceRepository, never()).save(any(Workspace.class));
    }

    @Test
    void workspaceOwnerCanArchiveWithoutDeletingItsProjects() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));

        service.archiveWorkspace(workspace.getId());

        assertThat(workspace.getArchivedAt()).isNotNull();
        verify(workspaceRepository).save(workspace);
    }

    @Test
    void projectDetailsRejectCrossWorkspaceProject() {
        UUID otherWorkspaceId = UUID.randomUUID();
        Workspace otherWorkspace = Workspace.builder()
                .id(otherWorkspaceId)
                .name("Other")
                .slug("other")
                .owner(user)
                .build();
        Project foreignProject = projectFor("Foreign project");
        foreignProject.setWorkspace(workspace);
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(otherWorkspaceId)).thenReturn(Optional.of(otherWorkspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                otherWorkspaceId, user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(WorkspaceMember.builder()
                        .id(new WorkspaceMemberId(otherWorkspaceId, user.getId()))
                        .workspace(otherWorkspace)
                        .user(user)
                        .role(WorkspaceRole.OWNER)
                        .status(MembershipStatus.ACTIVE)
                        .build()));
        when(projectRepository.findById(any())).thenReturn(Optional.of(foreignProject));

        assertThatThrownBy(() -> service.getProject(otherWorkspaceId, UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deletingProjectArchivesAndPreservesIt() {
        Project project = projectFor("Website");
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));

        service.archiveProject(workspace.getId(), project.getId());

        assertThat(project.getStatus()).isEqualTo(ProjectStatus.ARCHIVED);
        verify(projectRepository).save(project);
        verify(projectRepository, never()).delete(any(Project.class));
    }

    @Test
    void archivedWorkspaceIsNotAccessible() {
        workspace.setArchivedAt(Instant.now());
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));

        assertThatThrownBy(() -> service.getWorkspace(workspace.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(workspaceMemberRepository);
    }

    @Test
    void projectAdminCanUpdateProjectWithoutChangingWorkspaceRole() {
        Project project = projectFor("Website");
        WorkspaceMember member = ownerMembership();
        member.setRole(WorkspaceRole.MEMBER);
        ProjectMember projectAdmin = ProjectMember.builder()
                .id(new ProjectMemberId(project.getId(), user.getId()))
                .project(project)
                .user(user)
                .role(ProjectRole.ADMIN)
                .status(MembershipStatus.ACTIVE)
                .build();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member));
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(projectAdmin));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectResponse response = service.updateProject(
                workspace.getId(), project.getId(),
                new com.example.delivflowbackend.project.dto.UpdateProjectRequest(
                        "Website refresh", ""));

        assertThat(response.name()).isEqualTo("Website refresh");
        assertThat(response.description()).isNull();
        assertThat(member.getRole()).isEqualTo(WorkspaceRole.MEMBER);
    }

    @Test
    void membershipFailureRollsBackWorkspaceCreation() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlug("acme")).thenReturn(false);
        when(workspaceRepository.save(any(Workspace.class))).thenReturn(workspace);
        doThrow(new DataIntegrityViolationException("membership failure"))
                .when(workspaceMemberRepository).save(any(WorkspaceMember.class));

        assertThatThrownBy(() -> service.createWorkspace(
                new CreateWorkspaceRequest("Acme", "acme")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unauthenticatedAndUnverifiedUsersCannotCreateWorkspace() {
        doThrow(new AccessDeniedException("A valid Keycloak access token is required"))
                .when(currentUserService).getCurrentUser();
        assertThatThrownBy(() -> service.createWorkspace(
                new CreateWorkspaceRequest("Acme", "acme")))
                .isInstanceOf(AccessDeniedException.class);

        reset(currentUserService);
        doThrow(new AccessDeniedException("An active, verified account is required"))
                .when(currentUserService).getCurrentUser();
        assertThatThrownBy(() -> service.createWorkspace(
                new CreateWorkspaceRequest("Acme", "acme")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void unassignedWorkspaceMemberCannotListProjectMembers() {
        User member = new User();
        member.setId(UUID.randomUUID());
        member.setUsername("member");
        Project project = projectFor("Private project");

        when(currentUserService.getCurrentUser()).thenReturn(member);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), member.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(WorkspaceMember.builder()
                        .workspace(workspace).user(member).role(WorkspaceRole.MEMBER)
                        .status(MembershipStatus.ACTIVE).build()));
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), member.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listProjectMembers(workspace.getId(), project.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void assignedProjectClientCanListProjectMembers() {
        User client = new User();
        client.setId(UUID.randomUUID());
        client.setUsername("client");
        Project project = projectFor("Client project");

        when(currentUserService.getCurrentUser()).thenReturn(client);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(WorkspaceMember.builder()
                        .workspace(workspace).user(client).role(WorkspaceRole.MEMBER)
                        .status(MembershipStatus.ACTIVE).build()));
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), client.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ProjectMember.builder()
                        .project(project).user(client).role(ProjectRole.CLIENT)
                        .status(MembershipStatus.ACTIVE).build()));
        when(projectMemberRepository.findByIdProjectIdAndStatusOrderByCreatedAtAsc(
                project.getId(), MembershipStatus.ACTIVE)).thenReturn(List.of());

        assertThat(service.listProjectMembers(workspace.getId(), project.getId())).isEmpty();
    }

    private WorkspaceMember ownerMembership() {
        return WorkspaceMember.builder()
                .id(new WorkspaceMemberId(workspace.getId(), user.getId()))
                .workspace(workspace)
                .user(user)
                .role(WorkspaceRole.OWNER)
                .status(MembershipStatus.ACTIVE)
                .build();
    }

    private Project projectFor(String name) {
        return Project.builder()
                .id(UUID.randomUUID())
                .workspace(workspace)
                .name(name)
                .description("Launch")
                .status(ProjectStatus.ACTIVE)
                .createdBy(user)
                .createdAt(Instant.now())
                .build();
    }
}
