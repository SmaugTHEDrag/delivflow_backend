package com.example.delivflowbackend.project.dto;

import com.example.delivflowbackend.project.entity.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record UpdateProjectMemberRoleRequest(@NotNull ProjectRole role) {
}
