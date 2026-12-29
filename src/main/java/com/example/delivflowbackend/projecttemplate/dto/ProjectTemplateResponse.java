package com.example.delivflowbackend.projecttemplate.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectTemplateResponse(
        UUID id,
        UUID workspaceId,
        String name,
        String description,
        String defaultProjectName,
        String defaultProjectDescription,
        UUID createdByUserId,
        Instant createdAt,
        Instant updatedAt
) {
}
