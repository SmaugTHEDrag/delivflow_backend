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
import com.example.delivflowbackend.deliverable.entity.DeliverableStatus;
import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import com.example.delivflowbackend.deliverable.entity.Notification;
import com.example.delivflowbackend.deliverable.entity.NotificationChannel;
import com.example.delivflowbackend.deliverable.entity.NotificationStatus;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.deliverable.repository.NotificationRepository;
import com.example.delivflowbackend.deliverable.repository.DeliverableRepository;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.repository.IUserRepository;
import com.example.delivflowbackend.workspace.dto.CreateWorkspaceRequest;
import com.example.delivflowbackend.workspace.dto.AddWorkspaceMemberRequest;
import com.example.delivflowbackend.workspace.dto.MemberResponse;
import com.example.delivflowbackend.workspace.dto.UpdateWorkspaceMemberRoleRequest;
import com.example.delivflowbackend.workspace.dto.UpdateWorkspaceRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceResponse;
import com.example.delivflowbackend.workspace.entity.*;
import com.example.delivflowbackend.workspace.repository.WorkspaceMemberRepository;
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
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
    private final DeliverableRepository deliverableRepository;
    private final ActivityLogRepository activityLogRepository;
    private final NotificationRepository notificationRepository;

    @Transactional
    public WorkspaceResponse createWorkspace(CreateWorkspaceRequest request) {
        User creator = currentUserService.getCurrentUser();
        String name = request.name().trim();
        String slug = normalizeSlug(request.slug(), name);

        if (workspaceRepository.existsBySlug(slug)) {
            throw new ConflictException("Workspace slug already exists");
        }

        Workspace workspace = Workspace.builder()
                .name(name)
                .slug(slug)
                .owner(creator)
                .build();
        workspace = workspaceRepository.save(workspace);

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
                && workspaceRepository.existsBySlugAndIdNot(slug, workspaceId)) {
            throw new ConflictException("Workspace slug already exists");
        }

        workspace.setName(name);
        workspace.setSlug(slug);
        workspace = workspaceRepository.save(workspace);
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
        User creator = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspace(workspaceId);
        WorkspaceMember membership = requireActiveWorkspaceMember(workspace, creator);
        if (membership.getRole() != WorkspaceRole.OWNER) {
            throw new AccessDeniedException("Only workspace owners can create projects");
        }

        Project project = Project.builder()
                .workspace(workspace)
                .name(request.name().trim())
                .description(request.description() == null ? null : request.description().trim())
                .status(ProjectStatus.ACTIVE)
                .createdBy(creator)
                .build();
        project = projectRepository.save(project);

        ProjectMember member = ProjectMember.builder()
                .id(new ProjectMemberId(project.getId(), creator.getId()))
                .project(project)
                .user(creator)
                .role(ProjectRole.ADMIN)
                .status(MembershipStatus.ACTIVE)
                .joinedAt(Instant.now())
                .build();
        projectMemberRepository.save(member);
        recordActivity(creator, project, "PROJECT_CREATED", "PROJECT", project.getId(),
                "{\"name\":\"" + escapeJson(project.getName()) + "\"}");
        return toProjectResponse(project);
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
        return projects.stream().map(this::toProjectResponse).toList();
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
        return toProjectResponse(project);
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
        return toProjectResponse(project);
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
        String slug = source.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+", "")
                .replaceAll("-+$", "");
        if (slug.isBlank()) {
            throw new IllegalArgumentException("Workspace slug must contain letters or digits");
        }
        if (slug.length() > 100) {
            slug = slug.substring(0, 100).replaceAll("-+$", "");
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

    private String escapeJson(String value) {
        return value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private ProjectResponse toProjectResponse(Project project) {
        List<com.example.delivflowbackend.deliverable.entity.Deliverable> submitted =
                deliverableRepository.findByProjectIdOrderByCreatedAtDesc(project.getId()).stream()
                        .filter(deliverable -> deliverable.getStatus() != DeliverableStatus.DRAFT
                                && deliverable.getStatus() != DeliverableStatus.ARCHIVED)
                        .filter(deliverable -> deliverable.getStatus() != null)
                        .toList();
        int approved = (int) submitted.stream()
                .filter(deliverable -> deliverable.getStatus() == DeliverableStatus.APPROVED)
                .count();
        int inReview = (int) submitted.stream()
                .filter(deliverable -> deliverable.getStatus() == DeliverableStatus.IN_REVIEW)
                .count();
        int changesRequested = (int) submitted.stream()
                .filter(deliverable -> deliverable.getStatus() == DeliverableStatus.CHANGES_REQUESTED)
                .count();
        int total = submitted.size();
        int progress = total == 0 ? 0 : (approved * 100) / total;
        return new ProjectResponse(
                project.getId(),
                project.getWorkspace().getId(),
                project.getName(),
                project.getDescription(),
                project.getStatus(),
                project.getCreatedBy().getId(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                total,
                approved,
                inReview,
                changesRequested,
                progress);
    }
}
