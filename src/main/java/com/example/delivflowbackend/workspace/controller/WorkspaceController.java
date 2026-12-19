package com.example.delivflowbackend.workspace.controller;

import com.example.delivflowbackend.project.dto.CreateProjectRequest;
import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.project.dto.AssignProjectMemberRequest;
import com.example.delivflowbackend.project.dto.UpdateProjectMemberRoleRequest;
import com.example.delivflowbackend.project.dto.UpdateProjectRequest;
import com.example.delivflowbackend.workspace.dto.AddWorkspaceMemberRequest;
import com.example.delivflowbackend.workspace.dto.CreateWorkspaceRequest;
import com.example.delivflowbackend.workspace.dto.MemberResponse;
import com.example.delivflowbackend.workspace.dto.UpdateWorkspaceMemberRoleRequest;
import com.example.delivflowbackend.workspace.dto.UpdateWorkspaceRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceResponse;
import com.example.delivflowbackend.workspace.dto.WorkspaceStatisticsResponse;
import com.example.delivflowbackend.workspace.dto.WorkspaceDeliverableInsightsResponse;
import com.example.delivflowbackend.workspace.dto.WorkspaceFinancialInsightsResponse;
import com.example.delivflowbackend.deliverable.dto.ActivityResponse;
import com.example.delivflowbackend.workspace.service.WorkspaceService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/workspaces")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class WorkspaceController {
    private final WorkspaceService workspaceService;

    @PostMapping
    public ResponseEntity<WorkspaceResponse> createWorkspace(
            @Valid @RequestBody CreateWorkspaceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workspaceService.createWorkspace(request));
    }

    @GetMapping
    public List<WorkspaceResponse> listWorkspaces() {
        return workspaceService.listWorkspaces();
    }

    @GetMapping("/{workspaceId}")
    public WorkspaceResponse getWorkspace(@PathVariable UUID workspaceId) {
        return workspaceService.getWorkspace(workspaceId);
    }

    @GetMapping("/{workspaceId}/statistics")
    public WorkspaceStatisticsResponse getWorkspaceStatistics(@PathVariable UUID workspaceId) {
        return workspaceService.getWorkspaceStatistics(workspaceId);
    }

    @GetMapping("/{workspaceId}/deliverable-insights")
    public WorkspaceDeliverableInsightsResponse getWorkspaceDeliverableInsights(
            @PathVariable UUID workspaceId) {
        return workspaceService.getWorkspaceDeliverableInsights(workspaceId);
    }

    @GetMapping("/{workspaceId}/financials")
    public WorkspaceFinancialInsightsResponse getWorkspaceFinancialInsights(
            @PathVariable UUID workspaceId) {
        return workspaceService.getWorkspaceFinancialInsights(workspaceId);
    }

    @GetMapping("/{workspaceId}/activity")
    public List<ActivityResponse> getWorkspaceActivity(@PathVariable UUID workspaceId) {
        return workspaceService.getWorkspaceActivity(workspaceId);
    }

    @PatchMapping("/{workspaceId}")
    public WorkspaceResponse updateWorkspace(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody UpdateWorkspaceRequest request) {
        return workspaceService.updateWorkspace(workspaceId, request);
    }

    @DeleteMapping("/{workspaceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archiveWorkspace(@PathVariable UUID workspaceId) {
        workspaceService.archiveWorkspace(workspaceId);
    }

    @PostMapping("/{workspaceId}/projects")
    public ResponseEntity<ProjectResponse> createProject(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody CreateProjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workspaceService.createProject(workspaceId, request));
    }

    @GetMapping("/{workspaceId}/projects")
    public List<ProjectResponse> listProjects(@PathVariable UUID workspaceId) {
        return workspaceService.listProjects(workspaceId);
    }

    @GetMapping("/{workspaceId}/projects/{projectId}")
    public ProjectResponse getProject(
            @PathVariable UUID workspaceId,
            @PathVariable UUID projectId) {
        return workspaceService.getProject(workspaceId, projectId);
    }

    @PatchMapping("/{workspaceId}/projects/{projectId}")
    public ProjectResponse updateProject(
            @PathVariable UUID workspaceId,
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdateProjectRequest request) {
        return workspaceService.updateProject(workspaceId, projectId, request);
    }

    @DeleteMapping("/{workspaceId}/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archiveProject(
            @PathVariable UUID workspaceId,
            @PathVariable UUID projectId) {
        workspaceService.archiveProject(workspaceId, projectId);
    }

    @GetMapping("/{workspaceId}/members")
    public List<MemberResponse> listWorkspaceMembers(@PathVariable UUID workspaceId) {
        return workspaceService.listWorkspaceMembers(workspaceId);
    }

    @PostMapping("/{workspaceId}/members")
    public ResponseEntity<MemberResponse> addWorkspaceMember(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody AddWorkspaceMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workspaceService.addWorkspaceMember(workspaceId, request));
    }

    @PatchMapping("/{workspaceId}/members/{userId}")
    public MemberResponse updateWorkspaceMemberRole(
            @PathVariable UUID workspaceId,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateWorkspaceMemberRoleRequest request) {
        return workspaceService.updateWorkspaceMemberRole(workspaceId, userId, request);
    }

    @DeleteMapping("/{workspaceId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeWorkspaceMember(
            @PathVariable UUID workspaceId,
            @PathVariable UUID userId) {
        workspaceService.removeWorkspaceMember(workspaceId, userId);
    }

    @GetMapping("/{workspaceId}/projects/{projectId}/members")
    public List<MemberResponse> listProjectMembers(
            @PathVariable UUID workspaceId,
            @PathVariable UUID projectId) {
        return workspaceService.listProjectMembers(workspaceId, projectId);
    }

    @PostMapping("/{workspaceId}/projects/{projectId}/members")
    public ResponseEntity<MemberResponse> assignProjectMember(
            @PathVariable UUID workspaceId,
            @PathVariable UUID projectId,
            @Valid @RequestBody AssignProjectMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workspaceService.assignProjectMember(workspaceId, projectId, request));
    }

    @PatchMapping("/{workspaceId}/projects/{projectId}/members/{userId}")
    public MemberResponse updateProjectMemberRole(
            @PathVariable UUID workspaceId,
            @PathVariable UUID projectId,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateProjectMemberRoleRequest request) {
        return workspaceService.updateProjectMemberRole(
                workspaceId, projectId, userId, request);
    }

    @DeleteMapping("/{workspaceId}/projects/{projectId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeProjectMember(
            @PathVariable UUID workspaceId,
            @PathVariable UUID projectId,
            @PathVariable UUID userId) {
        workspaceService.removeProjectMember(workspaceId, projectId, userId);
    }
}
