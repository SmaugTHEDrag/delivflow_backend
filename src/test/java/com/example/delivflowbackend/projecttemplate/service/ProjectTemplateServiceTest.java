package com.example.delivflowbackend.projecttemplate.service;

import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.project.dto.CreateProjectRequest;
import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.project.service.ProjectCreationService;
import com.example.delivflowbackend.projecttemplate.dto.CreateProjectFromTemplateRequest;
import com.example.delivflowbackend.projecttemplate.dto.CreateProjectTemplateRequest;
import com.example.delivflowbackend.projecttemplate.dto.ProjectTemplateResponse;
import com.example.delivflowbackend.projecttemplate.dto.UpdateProjectTemplateRequest;
import com.example.delivflowbackend.projecttemplate.entity.ProjectTemplate;
import com.example.delivflowbackend.projecttemplate.repository.ProjectTemplateRepository;
import com.example.delivflowbackend.projecttemplate.cache.ProjectTemplateCacheService;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectTemplateServiceTest {
    @Mock private ProjectTemplateRepository projectTemplateRepository;
    @Mock private WorkspaceRepository workspaceRepository;
    @Mock private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock private ProjectCreationService projectCreationService;
    @Mock private CurrentUserService currentUserService;
    @Mock private ProjectTemplateCacheService projectTemplateCacheService;
    @InjectMocks private ProjectTemplateService service;

    private User actor;
    private Workspace workspace;

    @BeforeEach
    void setUp() {
        actor = new User();
        actor.setId(UUID.randomUUID());
        actor.setUsername("actor");
        workspace = Workspace.builder()
                .id(UUID.randomUUID())
                .name("Acme")
                .slug("acme")
                .owner(actor)
                .createdAt(Instant.now())
                .build();
    }

    @Test
    void ownerCreatesTemplate() {
        arrangeWorkspace(WorkspaceRole.OWNER);
        when(projectTemplateRepository.save(any(ProjectTemplate.class)))
                .thenAnswer(invocation -> withPersistenceValues(invocation.getArgument(0)));

        ProjectTemplateResponse response = service.createTemplate(
                workspace.getId(),
                new CreateProjectTemplateRequest(
                        " Website ", " Setup ", " Website ", " Launch "));

        assertThat(response.name()).isEqualTo("Website");
        assertThat(response.description()).isEqualTo("Setup");
        assertThat(response.defaultProjectName()).isEqualTo("Website");
        assertThat(response.createdByUserId()).isEqualTo(actor.getId());
        verify(projectTemplateCacheService).evictList(workspace.getId());
    }

    @Test
    void adminCanManageTemplatesButMemberCannot() {
        arrangeWorkspace(WorkspaceRole.ADMIN);
        when(projectTemplateRepository.save(any(ProjectTemplate.class)))
                .thenAnswer(invocation -> withPersistenceValues(invocation.getArgument(0)));
        assertThat(service.createTemplate(
                workspace.getId(),
                new CreateProjectTemplateRequest("Website", null, "Website", null)))
                .isNotNull();

        arrangeWorkspace(WorkspaceRole.MEMBER);
        assertThatThrownBy(() -> service.createTemplate(
                workspace.getId(),
                new CreateProjectTemplateRequest("Other", null, "Other", null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void listAndGetRequireOwnerOrAdminRole() {
        arrangeWorkspace(WorkspaceRole.ADMIN);
        ProjectTemplate template = template();
        when(projectTemplateRepository.findByWorkspaceIdAndDeletedAtIsNullOrderByCreatedAtDesc(
                workspace.getId())).thenReturn(List.of(template));
        when(projectTemplateRepository.findByIdAndWorkspaceIdAndDeletedAtIsNull(
                template.getId(), workspace.getId())).thenReturn(Optional.of(template));

        assertThat(service.listTemplates(workspace.getId())).hasSize(1);
        assertThat(service.getTemplate(workspace.getId(), template.getId()).id())
                .isEqualTo(template.getId());

        arrangeWorkspace(WorkspaceRole.MEMBER);
        assertThatThrownBy(() -> service.listTemplates(workspace.getId()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.getTemplate(workspace.getId(), template.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void listCacheHitIsReturnedAfterWorkspaceAuthorization() {
        arrangeWorkspace(WorkspaceRole.ADMIN);
        ProjectTemplateResponse cached = new ProjectTemplateResponse(
                UUID.randomUUID(),
                workspace.getId(),
                "Cached",
                null,
                "Cached",
                null,
                actor.getId(),
                Instant.now(),
                Instant.now());
        when(projectTemplateCacheService.getList(workspace.getId()))
                .thenReturn(Optional.of(List.of(cached)));

        assertThat(service.listTemplates(workspace.getId())).containsExactly(cached);
        verify(projectTemplateRepository, never())
                .findByWorkspaceIdAndDeletedAtIsNullOrderByCreatedAtDesc(any());
    }

    @Test
    void updateRequiresAFieldAndPreservesOmittedValues() {
        arrangeWorkspace(WorkspaceRole.ADMIN);
        ProjectTemplate template = template();
        when(projectTemplateRepository.findByIdAndWorkspaceIdAndDeletedAtIsNull(
                template.getId(), workspace.getId())).thenReturn(Optional.of(template));
        when(projectTemplateRepository.save(template)).thenReturn(template);

        UpdateProjectTemplateRequest request = new UpdateProjectTemplateRequest();
        request.setDescription("  Updated  ");
        ProjectTemplateResponse response = service.updateTemplate(
                workspace.getId(), template.getId(), request);

        assertThat(response.description()).isEqualTo("Updated");
        assertThat(response.name()).isEqualTo("Website");
        assertThat(response.defaultProjectName()).isEqualTo("Website");
        verify(projectTemplateCacheService).evictItem(workspace.getId(), template.getId());
        verify(projectTemplateCacheService).evictList(workspace.getId());

        UpdateProjectTemplateRequest empty = new UpdateProjectTemplateRequest();
        assertThatThrownBy(() -> service.updateTemplate(
                workspace.getId(), template.getId(), empty))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void duplicateCopiesOnlyReusableFieldsAndUsesCurrentActor() {
        arrangeWorkspace(WorkspaceRole.ADMIN);
        ProjectTemplate source = template();
        when(projectTemplateRepository.findByIdAndWorkspaceIdAndDeletedAtIsNull(
                source.getId(), workspace.getId())).thenReturn(Optional.of(source));
        when(projectTemplateRepository.save(any(ProjectTemplate.class)))
                .thenAnswer(invocation -> withPersistenceValues(invocation.getArgument(0)));

        ProjectTemplateResponse response = service.duplicateTemplate(
                workspace.getId(), source.getId());

        assertThat(response.id()).isNotEqualTo(source.getId());
        assertThat(response.name()).isEqualTo("Copy of Website");
        assertThat(response.description()).isEqualTo(source.getDescription());
        assertThat(response.defaultProjectName()).isEqualTo(source.getDefaultProjectName());
        assertThat(response.defaultProjectDescription())
                .isEqualTo(source.getDefaultProjectDescription());
        assertThat(response.createdByUserId()).isEqualTo(actor.getId());
        verify(projectTemplateCacheService).evictList(workspace.getId());
    }

    @Test
    void softDeleteExcludesTemplateFromLaterLookups() {
        arrangeWorkspace(WorkspaceRole.OWNER);
        ProjectTemplate template = template();
        when(projectTemplateRepository.findByIdAndWorkspaceIdAndDeletedAtIsNull(
                template.getId(), workspace.getId()))
                .thenReturn(Optional.of(template))
                .thenReturn(Optional.empty());
        when(projectTemplateRepository.save(template)).thenReturn(template);

        service.deleteTemplate(workspace.getId(), template.getId());

        assertThat(template.getDeletedAt()).isNotNull();
        verify(projectTemplateCacheService).evictItem(workspace.getId(), template.getId());
        verify(projectTemplateCacheService).evictList(workspace.getId());
        assertThatThrownBy(() -> service.getTemplate(workspace.getId(), template.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void crossWorkspaceTemplateLookupReturnsNotFound() {
        arrangeWorkspace(WorkspaceRole.OWNER);
        UUID templateId = UUID.randomUUID();
        when(projectTemplateRepository.findByIdAndWorkspaceIdAndDeletedAtIsNull(
                templateId, workspace.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTemplate(workspace.getId(), templateId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createProjectFromTemplateUsesDefaultsAndOverrides() {
        arrangeWorkspace(WorkspaceRole.OWNER);
        ProjectTemplate template = template();
        when(projectTemplateRepository.findByIdAndWorkspaceIdAndDeletedAtIsNull(
                template.getId(), workspace.getId())).thenReturn(Optional.of(template));
        ProjectResponse created = projectResponse();
        when(projectCreationService.createProject(
                workspace.getId(),
                new CreateProjectRequest("Website", "Default description")))
                .thenReturn(created);

        assertThat(service.createProjectFromTemplate(
                workspace.getId(),
                template.getId(),
                new CreateProjectFromTemplateRequest(null, null)))
                .isEqualTo(created);

        when(projectCreationService.createProject(
                workspace.getId(),
                new CreateProjectRequest("Override", null)))
                .thenReturn(created);
        assertThat(service.createProjectFromTemplate(
                workspace.getId(),
                template.getId(),
                new CreateProjectFromTemplateRequest(" Override ", " ")))
                .isEqualTo(created);
    }

    @Test
    void adminCannotCreateProjectFromTemplate() {
        arrangeWorkspace(WorkspaceRole.ADMIN);
        assertThatThrownBy(() -> service.createProjectFromTemplate(
                workspace.getId(),
                UUID.randomUUID(),
                new CreateProjectFromTemplateRequest(null, null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deletedTemplateCannotCreateProject() {
        arrangeWorkspace(WorkspaceRole.OWNER);
        UUID templateId = UUID.randomUUID();
        when(projectTemplateRepository.findByIdAndWorkspaceIdAndDeletedAtIsNull(
                templateId, workspace.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createProjectFromTemplate(
                workspace.getId(),
                templateId,
                new CreateProjectFromTemplateRequest(null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private void arrangeWorkspace(WorkspaceRole role) {
        when(currentUserService.getCurrentUser()).thenReturn(actor);
        when(workspaceRepository.findById(workspace.getId())).thenReturn(Optional.of(workspace));
        when(workspaceMemberRepository.findByIdWorkspaceIdAndIdUserIdAndStatus(
                workspace.getId(), actor.getId(), MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(WorkspaceMember.builder()
                        .id(new WorkspaceMemberId(workspace.getId(), actor.getId()))
                        .workspace(workspace)
                        .user(actor)
                        .role(role)
                        .status(MembershipStatus.ACTIVE)
                        .build()));
    }

    private ProjectTemplate template() {
        return ProjectTemplate.builder()
                .id(UUID.randomUUID())
                .workspace(workspace)
                .name("Website")
                .description("Setup")
                .defaultProjectName("Website")
                .defaultProjectDescription("Default description")
                .createdBy(actor)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    private ProjectTemplate withPersistenceValues(ProjectTemplate template) {
        if (template.getId() == null) {
            template.setId(UUID.randomUUID());
        }
        if (template.getCreatedAt() == null) {
            template.setCreatedAt(Instant.now());
        }
        if (template.getUpdatedAt() == null) {
            template.setUpdatedAt(Instant.now());
        }
        return template;
    }

    private ProjectResponse projectResponse() {
        return new ProjectResponse(
                UUID.randomUUID(),
                workspace.getId(),
                "Website",
                "Default description",
                com.example.delivflowbackend.project.entity.ProjectStatus.ACTIVE,
                actor.getId(),
                Instant.now(),
                Instant.now(),
                0,
                0,
                0,
                0,
                0);
    }
}
