package com.example.delivflowbackend.project.dto;

import com.example.delivflowbackend.project.entity.ProjectRole;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AssignProjectMemberRequest(
        @NotNull UUID userId,
        @NotNull ProjectRole role
) {
}
