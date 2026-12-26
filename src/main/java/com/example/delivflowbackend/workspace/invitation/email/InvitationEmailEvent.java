package com.example.delivflowbackend.workspace.invitation.email;

import java.time.Instant;
import java.util.UUID;

public record InvitationEmailEvent(
        String eventId,
        UUID invitationId,
        UUID workspaceId,
        String recipient,
        String workspaceName,
        String invitedRole,
        Instant expiresAt,
        String invitationToken,
        String acceptUrl) {
}
