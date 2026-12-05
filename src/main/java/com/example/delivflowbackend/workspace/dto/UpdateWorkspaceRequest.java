package com.example.delivflowbackend.workspace.dto;

import jakarta.validation.constraints.Size;

public record UpdateWorkspaceRequest(
        @Size(max = 160) String name,
        @Size(max = 100) String slug
) {
}
