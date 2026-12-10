package com.example.delivflowbackend.deliverable.dto;

import java.time.Instant;
import java.util.UUID;

public record DeliverableVersionResponse(
        UUID id,
        Integer versionNo,
        String description,
        String resourceUrl,
        String status,
        UUID submittedByUserId,
        Instant submittedAt,
        UUID createdByUserId,
        Instant createdAt,
        ApprovalResponse approval
) {}
