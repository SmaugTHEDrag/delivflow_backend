package com.example.delivflowbackend.workspace.invitation.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(
        prefix = "app.invitation-email.outbox-publisher",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class InvitationEmailOutboxPublisher {
    private static final Logger log =
            LoggerFactory.getLogger(InvitationEmailOutboxPublisher.class);

    private final InvitationEmailOutboxRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private static final int MAX_ATTEMPTS = 10;
    private static final long CONFIRM_TIMEOUT_SECONDS = 10;

    public InvitationEmailOutboxPublisher(
            InvitationEmailOutboxRepository repository,
            RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(
            fixedDelayString = "${app.invitation-email.outbox-poll-delay-ms:5000}",
            initialDelayString = "${app.invitation-email.outbox-poll-delay-ms:5000}")
    @Transactional
    public void publishReadyEvents() {
        List<InvitationEmailOutbox> ready = repository.findReady(Instant.now());
        for (InvitationEmailOutbox event : ready) {
            if (event.getAttempts() >= MAX_ATTEMPTS) {
                event.setStatus("FAILED");
                event.setLastError("Maximum publisher attempts reached");
                event.setUpdatedAt(Instant.now());
                continue;
            }
            try {
                CorrelationData correlationData = new CorrelationData(event.getEventId());
                rabbitTemplate.convertAndSend(
                        InvitationEmailRabbitConfiguration.EVENTS_EXCHANGE,
                        InvitationEmailRabbitConfiguration.INVITATION_EMAIL_ROUTING_KEY,
                        event.getPayload(),
                        correlationData);
                CorrelationData.Confirm confirm = correlationData.getFuture()
                        .get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (!confirm.isAck()) {
                    throw new IllegalStateException("RabbitMQ rejected the invitation email event");
                }
                if (correlationData.getReturned() != null) {
                    throw new IllegalStateException("RabbitMQ did not route the invitation email event");
                }
                event.setStatus("PUBLISHED");
                event.setPublishedAt(Instant.now());
                event.setAttempts(event.getAttempts() + 1);
                event.setLastError(null);
                event.setUpdatedAt(Instant.now());
            } catch (Exception exception) {
                int attempts = event.getAttempts() + 1;
                event.setAttempts(attempts);
                event.setStatus(attempts >= MAX_ATTEMPTS ? "FAILED" : "RETRY");
                event.setNextAttemptAt(Instant.now().plusSeconds(
                        Math.min(3600L, 30L * (1L << Math.min(attempts, 6)))));
                event.setLastError("RabbitMQ publish failed");
                event.setUpdatedAt(Instant.now());
                log.warn("Failed to publish workspace invitation email outbox event {}",
                        event.getEventId());
            }
        }
    }
}
