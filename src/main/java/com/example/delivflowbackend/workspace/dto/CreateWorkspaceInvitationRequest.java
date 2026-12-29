package com.example.delivflowbackend.workspace.dto;

import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateWorkspaceInvitationRequest(
        @NotBlank @Email String email,
        @NotNull WorkspaceRole role
) {}
