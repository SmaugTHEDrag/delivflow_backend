package com.example.delivflowbackend.deliverable.dto;

import java.time.Instant;
import java.util.UUID;

public record ActivityResponse(
        UUID id,
        UUID userId,
        String userName,
        String userAvatarUrl,
        String action,
        String entityType,
        UUID entityId,
        String metadata,
        Instant createdAt
) {}
