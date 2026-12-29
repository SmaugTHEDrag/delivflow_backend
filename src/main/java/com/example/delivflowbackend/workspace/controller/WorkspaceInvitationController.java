package com.example.delivflowbackend.workspace.controller;

import com.example.delivflowbackend.workspace.dto.CreateWorkspaceInvitationRequest;
import com.example.delivflowbackend.workspace.dto.WorkspaceInvitationResponse;
import com.example.delivflowbackend.workspace.service.WorkspaceInvitationService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class WorkspaceInvitationController {
    private final WorkspaceInvitationService invitationService;

    @PostMapping("/api/workspaces/{workspaceId}/invitations")
    public ResponseEntity<WorkspaceInvitationResponse> createInvitation(
            @PathVariable UUID workspaceId,
            @Valid @RequestBody CreateWorkspaceInvitationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invitationService.createInvitation(workspaceId, request));
    }

    @GetMapping("/api/workspaces/{workspaceId}/invitations")
    public List<WorkspaceInvitationResponse> listInvitations(@PathVariable UUID workspaceId) {
        return invitationService.listPendingInvitations(workspaceId);
    }

    @DeleteMapping("/api/workspaces/{workspaceId}/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelInvitation(
            @PathVariable UUID workspaceId,
            @PathVariable UUID invitationId) {
        invitationService.cancelInvitation(workspaceId, invitationId);
    }

    @PostMapping("/api/invitations/{token}/accept")
    public WorkspaceInvitationResponse acceptInvitation(@PathVariable String token) {
        return invitationService.acceptInvitation(token);
    }

    @PostMapping("/api/invitations/{token}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void declineInvitation(@PathVariable String token) {
        invitationService.declineInvitation(token);
    }
}
