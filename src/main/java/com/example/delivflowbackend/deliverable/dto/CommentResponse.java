package com.example.delivflowbackend.deliverable.dto;

import java.time.Instant;
import java.util.UUID;

public record CommentResponse(
        UUID id,
        UUID versionId,
        UUID userId,
        String userName,
        UUID parentCommentId,
        String content,
        Instant createdAt,
        Instant updatedAt
) {}
