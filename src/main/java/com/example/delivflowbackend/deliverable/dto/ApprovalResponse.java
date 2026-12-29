package com.example.delivflowbackend.deliverable.dto;

import java.time.Instant;
import java.util.UUID;

public record ApprovalResponse(
        UUID id,
        UUID decidedByUserId,
        String decision,
        String reason,
        Instant decidedAt
) {}
