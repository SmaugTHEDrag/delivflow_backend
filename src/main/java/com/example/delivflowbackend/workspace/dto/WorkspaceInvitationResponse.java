package com.example.delivflowbackend.workspace.dto;

import com.example.delivflowbackend.workspace.entity.WorkspaceRole;

import java.time.Instant;
import java.util.UUID;

public record WorkspaceInvitationResponse(
        UUID id,
        String email,
        WorkspaceRole role,
        String status,
        Instant expiresAt,
        Instant createdAt,
        String invitationToken
) {}
