package com.example.delivflowbackend.deliverable.controller;

import com.example.delivflowbackend.deliverable.dto.*;
import com.example.delivflowbackend.deliverable.service.DeliverableService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/projects/{projectId}")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class DeliverableController {
    private final DeliverableService deliverableService;

    @GetMapping("/deliverables")
    public List<DeliverableResponse> listDeliverables(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return deliverableService.listDeliverables(workspaceId, projectId,
                page == null ? 0 : page, size == null ? 50 : size);
    }

    @PostMapping("/deliverables")
    @ResponseStatus(HttpStatus.CREATED)
    public DeliverableResponse createDeliverable(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @Valid @RequestBody CreateDeliverableRequest request) {
        return deliverableService.createDeliverable(workspaceId, projectId, request);
    }

    @PatchMapping("/deliverables/{deliverableId}")
    public DeliverableResponse updateDeliverable(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID deliverableId,
            @Valid @RequestBody UpdateDeliverableRequest request) {
        return deliverableService.updateDeliverable(workspaceId, projectId, deliverableId, request);
    }

    @GetMapping("/deliverables/{deliverableId}")
    public DeliverableResponse getDeliverable(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID deliverableId) {
        return deliverableService.getDeliverable(workspaceId, projectId, deliverableId);
    }

    @PostMapping("/deliverables/{deliverableId}/submit")
    public DeliverableResponse submitDeliverable(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID deliverableId) {
        return deliverableService.submitDeliverable(workspaceId, projectId, deliverableId);
    }

    @GetMapping("/deliverables/{deliverableId}/versions/{versionId}/comments")
    public List<CommentResponse> listComments(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID deliverableId, @PathVariable UUID versionId) {
        return deliverableService.listComments(workspaceId, projectId, deliverableId, versionId);
    }

    @PostMapping("/deliverables/{deliverableId}/versions/{versionId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse createComment(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID deliverableId, @PathVariable UUID versionId,
            @Valid @RequestBody CreateCommentRequest request) {
        return deliverableService.createComment(workspaceId, projectId, deliverableId, versionId, request);
    }

    @PostMapping("/deliverables/{deliverableId}/versions/{versionId}/decision")
    public DeliverableResponse decide(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @PathVariable UUID deliverableId, @PathVariable UUID versionId,
            @Valid @RequestBody DecisionRequest request) {
        return deliverableService.decide(workspaceId, projectId, deliverableId, versionId, request);
    }

    @GetMapping("/activity")
    public List<ActivityResponse> listActivity(
            @PathVariable UUID workspaceId, @PathVariable UUID projectId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return deliverableService.listActivity(workspaceId, projectId,
                page == null ? 0 : page, size == null ? 50 : size);
    }
}
