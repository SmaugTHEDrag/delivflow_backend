package com.example.delivflowbackend.deliverable.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DeliverableResponse(
        UUID id,
        UUID projectId,
        String title,
        String description,
        String status,
        UUID createdByUserId,
        Instant createdAt,
        Instant updatedAt,
        List<DeliverableVersionResponse> versions
) {}
