package com.example.delivflowbackend.workspace.invitation.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

@Component
@ConditionalOnProperty(
        prefix = "app.invitation-email.consumer",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class InvitationEmailConsumer {
    private static final Logger log = LoggerFactory.getLogger(InvitationEmailConsumer.class);

    private final JsonMapper jsonMapper;
    private final InvitationEmailDeliveryService deliveryService;
    private final ResendInvitationEmailClient resendClient;
    private final InvitationEmailOutboxRepository outboxRepository;
    private final InvitationEmailPayloadCipher payloadCipher;

    public InvitationEmailConsumer(
            JsonMapper jsonMapper,
            InvitationEmailDeliveryService deliveryService,
            ResendInvitationEmailClient resendClient,
            InvitationEmailOutboxRepository outboxRepository,
            InvitationEmailPayloadCipher payloadCipher) {
        this.jsonMapper = jsonMapper;
        this.deliveryService = deliveryService;
        this.resendClient = resendClient;
        this.outboxRepository = outboxRepository;
        this.payloadCipher = payloadCipher;
    }

    @RabbitListener(
            queues = InvitationEmailRabbitConfiguration.INVITATION_EMAIL_QUEUE,
            autoStartup = "${spring.rabbitmq.listener.simple.auto-startup:true}")
    public void consume(String payload) {
        InvitationEmailEvent event;
        try {
            event = jsonMapper.readValue(payloadCipher.decrypt(payload), InvitationEmailEvent.class);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid invitation email event", exception);
        }

        if (!deliveryService.claim(event)) {
            return;
        }

        String resendMessageId;
        try {
            resendMessageId = resendClient.send(event);
            deliveryService.markSent(event.eventId(), resendMessageId);
        } catch (PermanentEmailDeliveryException permanent) {
            deliveryService.markFailed(event.eventId(), permanent.getMessage());
            markOutboxFailedBestEffort(event.eventId(), permanent.getMessage());
            throw permanent;
        } catch (Exception exception) {
            deliveryService.markFailed(event.eventId(), "Email delivery failed");
            throw new IllegalStateException("Workspace invitation email delivery failed", exception);
        }

        markOutboxSentBestEffort(event.eventId());
    }

    private void markOutboxSentBestEffort(String eventId) {
        try {
            outboxRepository.findByEventId(eventId).ifPresent(outbox -> {
                outbox.setStatus("SENT");
                outbox.setUpdatedAt(Instant.now());
                outboxRepository.save(outbox);
            });
        } catch (Exception exception) {
            log.warn("Invitation email {} was sent, but failed to update outbox status to SENT: {}",
                    eventId, exception.getClass().getSimpleName());
        }
    }

    private void markOutboxFailedBestEffort(String eventId, String reason) {
        try {
            outboxRepository.findByEventId(eventId).ifPresent(outbox -> {
                outbox.setStatus("FAILED");
                outbox.setLastError(reason);
                outbox.setUpdatedAt(Instant.now());
                outboxRepository.save(outbox);
            });
        } catch (Exception exception) {
            log.warn("Failed to update outbox status to FAILED for event {}: {}",
                    eventId, exception.getClass().getSimpleName());
        }
    }
}
