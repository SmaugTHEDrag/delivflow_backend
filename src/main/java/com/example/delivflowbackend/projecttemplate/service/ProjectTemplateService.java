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
import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProjectTemplateService {
    private final ProjectTemplateRepository projectTemplateRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final ProjectCreationService projectCreationService;
    private final CurrentUserService currentUserService;
    private final ProjectTemplateCacheService projectTemplateCacheService;

    @Transactional
    public ProjectTemplateResponse createTemplate(
            UUID workspaceId, CreateProjectTemplateRequest request) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);
        requireTemplateManager(membership);

        ProjectTemplate template = ProjectTemplate.builder()
                .workspace(workspace)
                .name(request.name().trim())
                .description(normalizeDescription(request.description()))
                .defaultProjectName(request.defaultProjectName().trim())
                .defaultProjectDescription(normalizeDescription(request.defaultProjectDescription()))
                .createdBy(actor)
                .build();
        ProjectTemplateResponse response = toResponse(projectTemplateRepository.save(template));
        runAfterCommit(() -> projectTemplateCacheService.evictList(workspaceId));
        return response;
    }

    @Transactional(readOnly = true)
    public List<ProjectTemplateResponse> listTemplates(UUID workspaceId) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);
        requireTemplateManager(membership);
        java.util.Optional<List<ProjectTemplateResponse>> cached =
                projectTemplateCacheService.getList(workspaceId);
        if (cached.isPresent()) {
            return cached.get();
        }

        List<ProjectTemplateResponse> responses = projectTemplateRepository
                .findByWorkspaceIdAndDeletedAtIsNullOrderByCreatedAtDesc(workspaceId)
                .stream()
                .map(this::toResponse)
                .toList();
        projectTemplateCacheService.putList(workspaceId, responses);
        return responses;
    }

    @Transactional(readOnly = true)
    public ProjectTemplateResponse getTemplate(UUID workspaceId, UUID templateId) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);
        requireTemplateManager(membership);
        java.util.Optional<ProjectTemplateResponse> cached =
                projectTemplateCacheService.getItem(workspaceId, templateId);
        if (cached.isPresent()) {
            return cached.get();
        }

        ProjectTemplateResponse response = toResponse(findActiveTemplate(workspaceId, templateId));
        projectTemplateCacheService.putItem(workspaceId, templateId, response);
        return response;
    }

    @Transactional
    public ProjectTemplateResponse updateTemplate(
            UUID workspaceId, UUID templateId, UpdateProjectTemplateRequest request) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);
        requireTemplateManager(membership);
        if (!request.hasUpdates()) {
            throw new IllegalArgumentException("At least one template field must be provided");
        }
        request.validate();

        ProjectTemplate template = findActiveTemplate(workspaceId, templateId);
        if (request.hasName()) {
            template.setName(request.getName().trim());
        }
        if (request.hasDescription()) {
            template.setDescription(normalizeDescription(request.getDescription()));
        }
        if (request.hasDefaultProjectName()) {
            template.setDefaultProjectName(request.getDefaultProjectName().trim());
        }
        if (request.hasDefaultProjectDescription()) {
            template.setDefaultProjectDescription(
                    normalizeDescription(request.getDefaultProjectDescription()));
        }
        ProjectTemplateResponse response = toResponse(projectTemplateRepository.save(template));
        runAfterCommit(() -> {
            projectTemplateCacheService.evictItem(workspaceId, templateId);
            projectTemplateCacheService.evictList(workspaceId);
        });
        return response;
    }

    @Transactional
    public ProjectTemplateResponse duplicateTemplate(UUID workspaceId, UUID templateId) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);
        requireTemplateManager(membership);
        ProjectTemplate source = findActiveTemplate(workspaceId, templateId);

        ProjectTemplate duplicate = ProjectTemplate.builder()
                .workspace(workspace)
                .name(copyName(source.getName()))
                .description(source.getDescription())
                .defaultProjectName(source.getDefaultProjectName())
                .defaultProjectDescription(source.getDefaultProjectDescription())
                .createdBy(actor)
                .build();
        ProjectTemplateResponse response = toResponse(projectTemplateRepository.save(duplicate));
        runAfterCommit(() -> projectTemplateCacheService.evictList(workspaceId));
        return response;
    }

    @Transactional
    public void deleteTemplate(UUID workspaceId, UUID templateId) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);
        requireTemplateManager(membership);
        ProjectTemplate template = findActiveTemplate(workspaceId, templateId);
        template.setDeletedAt(Instant.now());
        projectTemplateRepository.save(template);
        runAfterCommit(() -> {
            projectTemplateCacheService.evictItem(workspaceId, templateId);
            projectTemplateCacheService.evictList(workspaceId);
        });
    }

    @Transactional
    public ProjectResponse createProjectFromTemplate(
            UUID workspaceId,
            UUID templateId,
            CreateProjectFromTemplateRequest request) {
        User actor = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, actor);
        if (membership.getRole() != WorkspaceRole.OWNER) {
            throw new AccessDeniedException("Only workspace owners can create projects");
        }
        ProjectTemplate template = findActiveTemplate(workspaceId, templateId);

        String name = request.name() == null
                ? template.getDefaultProjectName()
                : request.name().trim();
        if (name.isBlank()) {
            throw new IllegalArgumentException("Project name must not be blank");
        }
        String description = request.description() == null
                ? template.getDefaultProjectDescription()
                : normalizeDescription(request.description());

        return projectCreationService.createProject(
                workspaceId, new CreateProjectRequest(name, description));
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

    private void requireTemplateManager(WorkspaceMember membership) {
        if (membership.getRole() != WorkspaceRole.OWNER
                && membership.getRole() != WorkspaceRole.ADMIN) {
            throw new AccessDeniedException(
                    "Only workspace owners or administrators can manage project templates");
        }
    }

    private ProjectTemplate findActiveTemplate(UUID workspaceId, UUID templateId) {
        return projectTemplateRepository
                .findByIdAndWorkspaceIdAndDeletedAtIsNull(templateId, workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Project template not found"));
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String normalized = description.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private String copyName(String sourceName) {
        String name = "Copy of " + sourceName;
        return name.length() <= 200 ? name : name.substring(0, 200);
    }

    private ProjectTemplateResponse toResponse(ProjectTemplate template) {
        return new ProjectTemplateResponse(
                template.getId(),
                template.getWorkspace().getId(),
                template.getName(),
                template.getDescription(),
                template.getDefaultProjectName(),
                template.getDefaultProjectDescription(),
                template.getCreatedBy().getId(),
                template.getCreatedAt(),
                template.getUpdatedAt());
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            action.run();
                        }
                    });
            return;
        }
        action.run();
    }
}
