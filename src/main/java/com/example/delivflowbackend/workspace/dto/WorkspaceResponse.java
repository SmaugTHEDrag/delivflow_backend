package com.example.delivflowbackend.workspace.dto;

import java.time.Instant;
import java.util.UUID;

public record WorkspaceResponse(
        UUID id,
        String name,
        String slug,
        UUID ownerUserId,
        String currentUserRole,
        Instant createdAt,
        Instant updatedAt
) {
}
