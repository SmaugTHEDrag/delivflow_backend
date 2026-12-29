package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(
        prefix = "app.invitation-email.consumer",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class InvitationEmailConsumer {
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

        try {
            String resendMessageId = resendClient.send(event);
            deliveryService.markSent(event.eventId(), resendMessageId);
            outboxRepository.findByEventId(event.eventId()).ifPresent(outbox -> {
                outbox.setStatus("SENT");
                outbox.setUpdatedAt(java.time.Instant.now());
                outboxRepository.save(outbox);
            });
        } catch (Exception exception) {
            deliveryService.markFailed(event.eventId(), "Email delivery failed");
            throw new IllegalStateException("Workspace invitation email delivery failed", exception);
        }
    }
}
