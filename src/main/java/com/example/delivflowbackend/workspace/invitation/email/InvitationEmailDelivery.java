package com.example.delivflowbackend.workspace.invitation.email;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workspace_invitation_email_delivery")
@Getter
@Setter
@NoArgsConstructor
public class InvitationEmailDelivery {
    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "invitation_id", nullable = false)
    private UUID invitationId;

    @Column(nullable = false, length = 254)
    private String recipient;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "resend_message_id", length = 255)
    private String resendMessageId;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "processing_started_at")
    private Instant processingStartedAt;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
