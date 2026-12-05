package com.example.delivflowbackend.workspace.dto;

import com.example.delivflowbackend.workspace.entity.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

public record UpdateWorkspaceMemberRoleRequest(@NotNull WorkspaceRole role) {
}
