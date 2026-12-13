package com.example.delivflowbackend.projecttemplate.controller;

import com.example.delivflowbackend.project.dto.ProjectResponse;
import com.example.delivflowbackend.projecttemplate.dto.CreateProjectFromTemplateRequest;
import com.example.delivflowbackend.projecttemplate.dto.CreateProjectTemplateRequest;
import com.example.delivflowbackend.projecttemplate.dto.ProjectTemplateResponse;
import com.example.delivflowbackend.projecttemplate.dto.UpdateProjectTemplateRequest;
import com.example.delivflowbackend.projecttemplate.service.ProjectTemplateService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/project-templates")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class ProjectTemplateController {
    private final ProjectTemplateService projectTemplateService;

    @GetMapping
    public List<ProjectTemplateResponse> listTemplates(@PathVariable UUID workspaceId) {
        return projectTemplateService.listTemplates(workspaceId);
    }

    @PostMapping
    public ResponseEntity<ProjectTemplateResponse> createTemplate(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody CreateProjectTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectTemplateService.createTemplate(workspaceId, request));
    }

    @GetMapping("/{templateId}")
    public ProjectTemplateResponse getTemplate(
            @PathVariable UUID workspaceId,
            @PathVariable UUID templateId) {
        return projectTemplateService.getTemplate(workspaceId, templateId);
    }

    @PatchMapping("/{templateId}")
    public ProjectTemplateResponse updateTemplate(
            @PathVariable UUID workspaceId,
            @PathVariable UUID templateId,
            @Valid @RequestBody UpdateProjectTemplateRequest request) {
        return projectTemplateService.updateTemplate(workspaceId, templateId, request);
    }

    @PostMapping("/{templateId}/duplicate")
    public ResponseEntity<ProjectTemplateResponse> duplicateTemplate(
            @PathVariable UUID workspaceId,
            @PathVariable UUID templateId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectTemplateService.duplicateTemplate(workspaceId, templateId));
    }

    @DeleteMapping("/{templateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTemplate(
            @PathVariable UUID workspaceId,
            @PathVariable UUID templateId) {
        projectTemplateService.deleteTemplate(workspaceId, templateId);
    }

    @PostMapping("/{templateId}/projects")
    public ResponseEntity<ProjectResponse> createProjectFromTemplate(
            @PathVariable UUID workspaceId,
            @PathVariable UUID templateId,
            @Valid @RequestBody CreateProjectFromTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectTemplateService.createProjectFromTemplate(
                        workspaceId, templateId, request));
    }
}
