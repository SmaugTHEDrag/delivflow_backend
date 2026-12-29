package com.example.delivflowbackend.project.service;

import com.example.delivflowbackend.common.exception.ResourceNotFoundException;
import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.deliverable.entity.ActivityLog;
import com.example.delivflowbackend.deliverable.entity.DeliverableStatus;
import com.example.delivflowbackend.deliverable.repository.ActivityLogRepository;
import com.example.delivflowbackend.deliverable.repository.DeliverableRepository;
import com.example.delivflowbackend.project.dto.CreateProjectRequest;
import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.project.entity.Project;
import com.example.delivflowbackend.project.entity.ProjectMember;
import com.example.delivflowbackend.project.entity.ProjectMemberId;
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
import com.example.delivflowbackend.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProjectCreationService {
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final DeliverableRepository deliverableRepository;
    private final ActivityLogRepository activityLogRepository;
    private final CurrentUserService currentUserService;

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
                .description(normalizeDescription(request.description()))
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
        recordActivity(creator, project);
        return toProjectResponse(project);
    }

    public ProjectResponse toProjectResponse(Project project) {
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
        return toProjectResponse(project, total, approved, inReview, changesRequested);
    }

    public List<ProjectResponse> toProjectResponses(List<Project> projects) {
        if (projects.isEmpty()) {
            return List.of();
        }
        Map<UUID, int[]> countsByProject = new HashMap<>();
        for (Project project : projects) {
            countsByProject.put(project.getId(), new int[4]);
        }
        List<UUID> projectIds = projects.stream().map(Project::getId).toList();
        for (Object[] row : deliverableRepository.summarizeSubmittedByProject(
                projectIds,
                List.of(DeliverableStatus.DRAFT, DeliverableStatus.ARCHIVED))) {
            UUID projectId = (UUID) row[0];
            DeliverableStatus status = (DeliverableStatus) row[1];
            int count = ((Number) row[2]).intValue();
            int[] counts = countsByProject.get(projectId);
            if (counts == null) {
                continue;
            }
            counts[0] += count;
            if (status == DeliverableStatus.APPROVED) counts[1] += count;
            if (status == DeliverableStatus.IN_REVIEW) counts[2] += count;
            if (status == DeliverableStatus.CHANGES_REQUESTED) counts[3] += count;
        }
        return projects.stream()
                .map(project -> {
                    int[] counts = countsByProject.get(project.getId());
                    return toProjectResponse(project, counts[0], counts[1], counts[2], counts[3]);
                })
                .toList();
    }

    private ProjectResponse toProjectResponse(
            Project project, int total, int approved, int inReview, int changesRequested) {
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

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String normalized = description.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private void recordActivity(User actor, Project project) {
        activityLogRepository.save(ActivityLog.builder()
                .user(actor)
                .workspace(project.getWorkspace())
                .project(project)
                .action("PROJECT_CREATED")
                .entityType("PROJECT")
                .entityId(project.getId())
                .metadata("{\"name\":\"" + escapeJson(project.getName()) + "\"}")
                .build());
    }

    private String escapeJson(String value) {
        return value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
