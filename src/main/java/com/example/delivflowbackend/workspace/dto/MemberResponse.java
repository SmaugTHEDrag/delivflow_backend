package com.example.delivflowbackend.workspace.dto;

import java.util.UUID;

public record MemberResponse(
        UUID userId,
        String fullName,
        String email,
        String role,
        String avatarUrl,
        String keycloakId
) {
}
