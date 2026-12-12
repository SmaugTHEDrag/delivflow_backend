package com.example.delivflowbackend.project.dto;

import com.example.delivflowbackend.project.entity.ProjectStatus;

import java.time.Instant;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        UUID workspaceId,
        String name,
        String description,
        ProjectStatus status,
        UUID createdByUserId,
        Instant createdAt,
        Instant updatedAt,
        int totalSubmittedDeliverables,
        int approvedDeliverables,
        int inReviewDeliverables,
        int changesRequestedDeliverables,
        int progressPercentage
) {
}
