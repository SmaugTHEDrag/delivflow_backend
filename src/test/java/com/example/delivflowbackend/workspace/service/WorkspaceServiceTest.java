package com.example.delivflowbackend.workspace.service;

import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.exception.ConflictException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.project.dto.CreateProjectRequest;
import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.project.entity.*;
import com.example.delivflowbackend.project.repository.ProjectMemberRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import com.example.delivflowbackend.project.service.ProjectCreationService;
import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import com.example.delivflowbackend.deliverable.repository.DeliverableRepository;
import com.example.delivflowbackend.deliverable.entity.DeliverableStatus;
import java.util.Set;
import com.example.delivflowbackend.invoice.repository.InvoiceRepository;
import com.example.delivflowbackend.invoice.repository.InvoicePaymentRepository;
import com.example.delivflowbackend.invoice.entity.Invoice;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.math.BigDecimal;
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
    @Mock private DeliverableRepository deliverableRepository;
    @Mock private ActivityLogRepository activityLogRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private InvoicePaymentRepository invoicePaymentRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private IUserRepository userRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private ProjectCreationService projectCreationService;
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
        lenient().when(projectCreationService.toProjectResponse(any(Project.class)))
                .thenAnswer(invocation -> projectResponse(invocation.getArgument(0)));
        lenient().when(projectCreationService.toProjectResponses(anyList()))
                .thenAnswer(invocation -> invocation.<java.util.List<Project>>getArgument(0).stream()
                        .map(project -> projectResponse(project))
                        .toList());
    }

    @Test
    void workspaceCreationCreatesOwnerMembershipTransactionally() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlugAndArchivedAtIsNull("acme")).thenReturn(false);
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
    void generatedSlugAppendsUniqueSuffixWhenBaseSlugExists() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlugAndArchivedAtIsNull("sunrise-studio")).thenReturn(true);
        when(workspaceRepository.existsBySlugAndArchivedAtIsNull(argThat(s -> s != null && s.startsWith("sunrise-studio-"))))
                .thenReturn(false);
        when(workspaceRepository.save(any(Workspace.class))).thenAnswer(invocation -> {
            Workspace saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        WorkspaceResponse response = service.createWorkspace(
                new CreateWorkspaceRequest("Sunrise Studio", null));

        assertThat(response.slug()).matches("^sunrise-studio-[a-f0-9]{6}$");
    }

    @Test
    void explicitDuplicateSlugStillThrowsConflict() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlugAndArchivedAtIsNull("sunrise-studio")).thenReturn(true);

        assertThatThrownBy(() -> service.createWorkspace(
                new CreateWorkspaceRequest("Sunrise Studio", "sunrise-studio")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void unicodeWorkspaceNameFoldsDiacriticsAndVietnameseD() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlugAndArchivedAtIsNull("du-an-doi-a")).thenReturn(false);
        when(workspaceRepository.save(any(Workspace.class))).thenAnswer(invocation -> {
            Workspace saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        WorkspaceResponse response = service.createWorkspace(
                new CreateWorkspaceRequest("Dự án Đội A", null));

        assertThat(response.slug()).isEqualTo("du-an-doi-a");
    }

    @Test
    void generatedSlugRetriesOnDataIntegrityViolationThenThrowsConflict() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlugAndArchivedAtIsNull(anyString())).thenReturn(false);
        when(workspaceRepository.save(any(Workspace.class)))
                .thenThrow(new DataIntegrityViolationException("uq_workspaces_slug_active"));

        assertThatThrownBy(() -> service.createWorkspace(
                new CreateWorkspaceRequest("Race Studio", null)))
                .isInstanceOf(ConflictException.class);

        verify(workspaceRepository, times(3)).save(any(Workspace.class));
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
    void createProjectDelegatesToProjectCreationService() {
        Project project = projectFor("Website");
        CreateProjectRequest request = new CreateProjectRequest("Website", "Launch");
        ProjectResponse expected = projectResponse(project);
        when(projectCreationService.createProject(workspace.getId(), request)).thenReturn(expected);

        ProjectResponse response = service.createProject(
                workspace.getId(), request);

        assertThat(response.name()).isEqualTo("Website");
        verify(projectCreationService).createProject(workspace.getId(), request);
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
        when(workspaceRepository.existsBySlugAndArchivedAtIsNullAndIdNot("acme-studio", workspace.getId()))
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
        when(workspaceRepository.existsBySlugAndArchivedAtIsNullAndIdNot("other-workspace", workspace.getId()))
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

    @ParameterizedTest
    @EnumSource(value = ProjectRole.class, names = {"ADMIN", "AGENCY_OWNER"})
    void projectManagerRolesDoNotChangeWorkspaceRole(ProjectRole projectRole) {
        Project project = projectFor("Website");
        WorkspaceMember workspaceMember = ownerMembership();
        workspaceMember.setRole(WorkspaceRole.MEMBER);
        ProjectMember projectMember = ProjectMember.builder()
                .id(new ProjectMemberId(project.getId(), user.getId()))
                .project(project)
                .user(user)
                .role(projectRole)
                .status(MembershipStatus.ACTIVE)
                .build();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(workspaceMember));
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));
        when(projectMemberRepository.findByIdProjectIdAndIdUserIdAndStatus(
                project.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(projectMember));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.updateProject(workspace.getId(), project.getId(),
                new com.example.delivflowbackend.project.dto.UpdateProjectRequest("Updated", null));

        assertThat(workspaceMember.getRole()).isEqualTo(WorkspaceRole.MEMBER);
    }

    @Test
    void removingWorkspaceMemberRevokesProjectMemberships() {
        UUID targetUserId = UUID.randomUUID();
        WorkspaceMember target = WorkspaceMember.builder()
                .id(new WorkspaceMemberId(workspace.getId(), targetUserId))
                .workspace(workspace)
                .role(WorkspaceRole.MEMBER)
                .status(MembershipStatus.ACTIVE)
                .build();
        User targetUser = new User();
        targetUser.setId(targetUserId);
        target.setUser(targetUser);
        ProjectMember projectMember = ProjectMember.builder()
                .id(new ProjectMemberId(UUID.randomUUID(), targetUserId))
                .project(projectFor("Website"))
                .user(targetUser)
                .role(ProjectRole.MEMBER)
                .status(MembershipStatus.ACTIVE)
                .build();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), targetUserId, MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(target));
        when(projectMemberRepository.findWorkspaceProjectMemberships(
                workspace.getId(), targetUserId))
                .thenReturn(List.of(projectMember));

        service.removeWorkspaceMember(workspace.getId(), targetUserId);

        verify(projectMemberRepository).delete(projectMember);
    }

    @Test
    void membershipFailureRollsBackWorkspaceCreation() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.existsBySlugAndArchivedAtIsNull("acme")).thenReturn(false);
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

    @Test
    void workspaceStatisticsCountEveryStatusAndStayScopedToWorkspace() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(projectRepository.countByWorkspaceAndStatus(workspace.getId()))
                .thenReturn(List.of(
                        new Object[]{ProjectStatus.ACTIVE, 3L},
                        new Object[]{ProjectStatus.COMPLETED, 2L},
                        new Object[]{ProjectStatus.ON_HOLD, 1L},
                        new Object[]{ProjectStatus.ARCHIVED, 4L}));

        var response = service.getWorkspaceStatistics(workspace.getId());

        assertThat(response.totalProjects()).isEqualTo(10);
        assertThat(response.activeProjects()).isEqualTo(3);
        assertThat(response.completedProjects()).isEqualTo(2);
        assertThat(response.onHoldProjects()).isEqualTo(1);
        assertThat(response.archivedProjects()).isEqualTo(4);
        verify(projectRepository).countByWorkspaceAndStatus(workspace.getId());
    }

    @Test
    void emptyWorkspaceStatisticsReturnZeros() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(projectRepository.countByWorkspaceAndStatus(workspace.getId())).thenReturn(List.of());

        var response = service.getWorkspaceStatistics(workspace.getId());

        assertThat(response.totalProjects()).isZero();
        assertThat(response.activeProjects()).isZero();
        assertThat(response.completedProjects()).isZero();
        assertThat(response.onHoldProjects()).isZero();
        assertThat(response.archivedProjects()).isZero();
    }

    @Test
    void ownerAdminAndMemberCanReadWorkspaceStatisticsScopedByRole() {
        for (WorkspaceRole role : List.of(WorkspaceRole.OWNER, WorkspaceRole.ADMIN)) {
            WorkspaceMember membership = ownerMembership();
            membership.setRole(role);
            reset(projectRepository);
            when(currentUserService.getCurrentUser()).thenReturn(user);
            when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
            when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                    workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                    .thenReturn(Optional.of(membership));
            when(projectRepository.countByWorkspaceAndStatus(workspace.getId())).thenReturn(List.of());

            assertThat(service.getWorkspaceStatistics(workspace.getId()).totalProjects()).isZero();
            verify(projectRepository).countByWorkspaceAndStatus(workspace.getId());
        }

        WorkspaceMember regularMember = ownerMembership();
        regularMember.setRole(WorkspaceRole.MEMBER);
        reset(projectRepository);
        Project assignedActive = Project.builder()
                .id(UUID.randomUUID()).workspace(workspace).name("Assigned").status(ProjectStatus.ACTIVE).build();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(regularMember));
        when(projectRepository.findActiveAssignedProjects(workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(List.of(assignedActive));

        var memberStats = service.getWorkspaceStatistics(workspace.getId());
        assertThat(memberStats.totalProjects()).isEqualTo(1);
        assertThat(memberStats.activeProjects()).isEqualTo(1);
        verify(projectRepository, never()).countByWorkspaceAndStatus(any());
    }

    @Test
    void workspaceStatisticsRejectNonMemberAndInvalidWorkspace() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getWorkspaceStatistics(workspace.getId()))
                .isInstanceOf(AccessDeniedException.class);
        verify(projectRepository, never()).countByWorkspaceAndStatus(any());

        UUID missingWorkspaceId = UUID.randomUUID();
        when(workspaceRepository.findById(missingWorkspaceId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getWorkspaceStatistics(missingWorkspaceId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deliverableInsightsCountStatusesWithoutLoadingEntities() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(ownerMembership()));
        when(deliverableRepository.countByWorkspaceAndStatus(workspace.getId()))
                .thenReturn(List.of(
                        new Object[]{DeliverableStatus.DRAFT, 2L},
                        new Object[]{DeliverableStatus.IN_REVIEW, 3L},
                        new Object[]{DeliverableStatus.CHANGES_REQUESTED, 1L},
                        new Object[]{DeliverableStatus.APPROVED, 4L},
                        new Object[]{DeliverableStatus.ARCHIVED, 1L}));

        var response = service.getWorkspaceDeliverableInsights(workspace.getId());

        assertThat(response.totalDeliverables()).isEqualTo(11);
        assertThat(response.pendingClientReviews()).isEqualTo(3);
        assertThat(response.draftDeliverables()).isEqualTo(2);
        verify(deliverableRepository).countByWorkspaceAndStatus(workspace.getId());
    }

    @Test
    void financialInsightsRequireOwnerOrAdminAndCalculateIssuedVndOnly() {
        WorkspaceMember member = ownerMembership();
        member.setRole(WorkspaceRole.MEMBER);
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member));

        assertThatThrownBy(() -> service.getWorkspaceFinancialInsights(workspace.getId()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(invoiceRepository, invoicePaymentRepository);

        member.setRole(WorkspaceRole.ADMIN);
        UUID invoiceId = UUID.randomUUID();
        Invoice invoice = Invoice.builder()
                .id(invoiceId)
                .workspaceId(workspace.getId())
                .status(InvoiceStatus.ISSUED)
                .total(new BigDecimal("1000000.00"))
                .currencyCode("VND")
                .dueDate(java.time.LocalDate.now().minusDays(1))
                .build();
        InvoicePaymentRepository.InvoicePaymentTotal paymentTotal =
                mock(InvoicePaymentRepository.InvoicePaymentTotal.class);
        when(paymentTotal.getInvoiceId()).thenReturn(invoiceId);
        when(paymentTotal.getAmountPaid()).thenReturn(new BigDecimal("400000.00"));
        when(invoiceRepository.findByWorkspaceIdAndStatus(workspace.getId(), InvoiceStatus.ISSUED))
                .thenReturn(List.of(invoice));
        when(invoicePaymentRepository.sumActiveByInvoiceIds(List.of(invoiceId)))
                .thenReturn(List.of(paymentTotal));

        var response = service.getWorkspaceFinancialInsights(workspace.getId());

        assertThat(response.totalInvoiced()).isEqualByComparingTo("1000000.00");
        assertThat(response.totalPaid()).isEqualByComparingTo("400000.00");
        assertThat(response.outstandingBalance()).isEqualByComparingTo("600000.00");
        assertThat(response.partiallyPaidInvoiceCount()).isEqualTo(1);
        assertThat(response.overdueInvoiceCount()).isEqualTo(1);
    }

    @Test
    void workspaceActivityUsesLatestLimitAndMembershipAuthorization() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getWorkspaceActivity(workspace.getId()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(activityLogRepository);
    }

    @Test
    void clientDeliverableInsightsAndWorkspaceActivityAreScopedToAssignedProjectsAndHideInvoices() {
        WorkspaceMember member = ownerMembership();
        member.setRole(WorkspaceRole.MEMBER);
        Project assignedProject = Project.builder()
                .id(UUID.randomUUID()).workspace(workspace).name("Client Project").status(ProjectStatus.ACTIVE).build();
        ProjectMember clientMembership = ProjectMember.builder()
                .project(assignedProject).user(user).role(ProjectRole.CLIENT).status(MembershipStatus.ACTIVE).build();

        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), user.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(member));
        when(projectMemberRepository.findWorkspaceProjectMemberships(workspace.getId(), user.getId()))
                .thenReturn(List.of(clientMembership));
        when(deliverableRepository.countByProjectIdInAndStatusExcludingDraft(
                List.of(assignedProject.getId()), DeliverableStatus.DRAFT))
                .thenReturn(List.<Object[]>of(new Object[]{DeliverableStatus.IN_REVIEW, 2L}));

        var insights = service.getWorkspaceDeliverableInsights(workspace.getId());
        assertThat(insights.totalDeliverables()).isEqualTo(2);
        assertThat(insights.draftDeliverables()).isZero();
        verify(deliverableRepository, never()).countByWorkspaceAndStatus(any());
        verify(deliverableRepository, never()).countByWorkspaceAndStatusExcludingDraft(any(), any());

        ActivityLog invoiceEvent = ActivityLog.builder()
                .id(UUID.randomUUID()).workspace(workspace).project(assignedProject)
                .action("INVOICE_CREATED").entityType("INVOICE").entityId(UUID.randomUUID()).build();
        ActivityLog submittedEvent = ActivityLog.builder()
                .id(UUID.randomUUID()).workspace(workspace).project(assignedProject)
                .action("DELIVERABLE_SUBMITTED").entityType("DELIVERABLE").entityId(UUID.randomUUID()).build();
        when(deliverableRepository.findByProjectIdInOrderByCreatedAtDesc(Set.of(assignedProject.getId())))
                .thenReturn(List.of());
        when(activityLogRepository.findByWorkspaceIdAndProjectIdInOrderByCreatedAtDesc(
                eq(workspace.getId()), eq(List.of(assignedProject.getId())), any()))
                .thenReturn(List.of(invoiceEvent, submittedEvent));

        var activities = service.getWorkspaceActivity(workspace.getId());
        assertThat(activities).hasSize(1);
        assertThat(activities.getFirst().action()).isEqualTo("DELIVERABLE_SUBMITTED");
        verify(activityLogRepository, never()).findByWorkspaceIdOrderByCreatedAtDesc(any(), any());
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

    private ProjectResponse projectResponse(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getWorkspace().getId(),
                project.getName(),
                project.getDescription(),
                project.getStatus(),
                project.getCreatedBy().getId(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                0,
                0,
                0,
                0,
                0);
    }
}
