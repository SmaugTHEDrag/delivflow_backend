package com.example.delivflowbackend.workspace.invitation.email;

import com.example.delivflowbackend.workspace.entity.Workspace;
import com.example.delivflowbackend.workspace.entity.WorkspaceInvitation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

@Service
public class InvitationEmailOutboxService {
    private final InvitationEmailOutboxRepository repository;
    private final InvitationEmailProperties properties;
    private final JsonMapper jsonMapper;
    private final InvitationEmailPayloadCipher payloadCipher;

    public InvitationEmailOutboxService(
            InvitationEmailOutboxRepository repository,
            InvitationEmailProperties properties,
            JsonMapper jsonMapper,
            InvitationEmailPayloadCipher payloadCipher) {
        this.repository = repository;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.payloadCipher = payloadCipher;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void create(Workspace workspace, WorkspaceInvitation invitation, String token) {
        String eventId = UUID.randomUUID().toString();
        String acceptUrl = properties.getAcceptUrlTemplate()
                .replace("{token}", token);
        InvitationEmailEvent event = new InvitationEmailEvent(
                eventId,
                invitation.getId(),
                workspace.getId(),
                invitation.getInvitedEmail(),
                workspace.getName(),
                invitation.getInvitedRole().name(),
                invitation.getExpiresAt(),
                token,
                acceptUrl);
        String payload;
        try {
            payload = payloadCipher.encrypt(jsonMapper.writeValueAsString(event));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not serialize invitation email event", exception);
        }

        InvitationEmailOutbox outbox = new InvitationEmailOutbox();
        outbox.setId(UUID.randomUUID());
        outbox.setEventId(eventId);
        outbox.setInvitationId(invitation.getId());
        outbox.setEventType("WorkspaceInvitationEmailRequested");
        outbox.setPayload(payload);
        outbox.setStatus("PENDING");
        outbox.setAttempts(0);
        outbox.setNextAttemptAt(Instant.now());
        Instant now = Instant.now();
        outbox.setCreatedAt(now);
        outbox.setUpdatedAt(now);
        repository.save(outbox);
    }
}
