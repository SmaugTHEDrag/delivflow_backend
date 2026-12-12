package com.example.delivflowbackend.deliverable.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        String type,
        String title,
        String body,
        String referenceType,
        UUID referenceId,
        UUID workspaceId,
        UUID projectId,
        boolean unread,
        Instant createdAt,
        Instant readAt
) {}
