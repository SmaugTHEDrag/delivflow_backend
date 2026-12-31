package com.example.delivflowbackend.workspace.invitation.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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

    static final int MAX_ATTEMPTS = 10;
    private static final long CONFIRM_TIMEOUT_SECONDS = 10;
    private static final long PUBLISH_LEASE_SECONDS = 60;

    private final InvitationEmailOutboxRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private final TransactionTemplate transactionTemplate;
    private final InvitationEmailProperties properties;

    public InvitationEmailOutboxPublisher(
            InvitationEmailOutboxRepository repository,
            RabbitTemplate rabbitTemplate,
            PlatformTransactionManager transactionManager,
            InvitationEmailProperties properties) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.properties = properties;
    }

    @Scheduled(
            fixedDelayString = "${app.invitation-email.outbox-poll-delay-ms:5000}",
            initialDelayString = "${app.invitation-email.outbox-poll-delay-ms:5000}")
    public void publishReadyEvents() {
        List<ClaimedOutboxEvent> batch = claimReadyBatch();
        for (ClaimedOutboxEvent event : batch) {
            publishSingleEvent(event);
        }
    }

    @Scheduled(
            fixedDelayString = "${app.invitation-email.outbox-cleanup-delay-ms:3600000}",
            initialDelayString = "60000")
    public void cleanupCompletedEvents() {
        int retentionDays = Math.max(1, properties.getOutboxRetentionDays());
        Instant cutoff = Instant.now().minus(Duration.ofDays(retentionDays));
        Integer deleted = transactionTemplate.execute(status -> repository.deleteCompletedBefore(cutoff));
        if (deleted != null && deleted > 0) {
            log.info("Purged {} completed invitation email outbox rows older than {} days",
                    deleted, retentionDays);
        }
    }

    private List<ClaimedOutboxEvent> claimReadyBatch() {
        int batchSize = Math.max(1, properties.getOutboxBatchSize());
        List<ClaimedOutboxEvent> claimed = transactionTemplate.execute(status -> {
            Instant now = Instant.now();
            List<InvitationEmailOutbox> ready = repository.findReadyBatch(now, batchSize);
            List<ClaimedOutboxEvent> result = new ArrayList<>();
            for (InvitationEmailOutbox row : ready) {
                if (row.getAttempts() >= MAX_ATTEMPTS) {
                    row.setStatus("FAILED");
                    row.setLastError("Maximum publisher attempts reached");
                    row.setUpdatedAt(now);
                    repository.save(row);
                    continue;
                }
                row.setStatus("RETRY");
                row.setNextAttemptAt(now.plusSeconds(PUBLISH_LEASE_SECONDS));
                row.setUpdatedAt(now);
                repository.save(row);
                result.add(new ClaimedOutboxEvent(row.getId(), row.getEventId(), row.getPayload()));
            }
            return result;
        });
        return claimed == null ? List.of() : claimed;
    }

    private void publishSingleEvent(ClaimedOutboxEvent event) {
        try {
            CorrelationData correlationData = new CorrelationData(event.eventId());
            rabbitTemplate.convertAndSend(
                    InvitationEmailRabbitConfiguration.EVENTS_EXCHANGE,
                    InvitationEmailRabbitConfiguration.INVITATION_EMAIL_ROUTING_KEY,
                    event.payload(),
                    correlationData);
            CorrelationData.Confirm confirm = correlationData.getFuture()
                    .get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!confirm.ack()) {
                throw new IllegalStateException("RabbitMQ rejected the invitation email event");
            }
            if (correlationData.getReturned() != null) {
                throw new IllegalStateException("RabbitMQ did not route the invitation email event");
            }
            markPublished(event.id());
        } catch (Exception exception) {
            markPublishFailed(event.id(), event.eventId(), exception);
        }
    }

    private void markPublished(UUID id) {
        transactionTemplate.executeWithoutResult(status ->
                repository.findById(id).ifPresent(row -> {
                    Instant now = Instant.now();
                    if (!"SENT".equals(row.getStatus())) {
                        row.setStatus("PUBLISHED");
                    }
                    row.setPublishedAt(now);
                    row.setAttempts(row.getAttempts() + 1);
                    row.setLastError(null);
                    row.setUpdatedAt(now);
                    repository.save(row);
                }));
    }

    private void markPublishFailed(UUID id, String eventId, Exception exception) {
        String errorSummary = exception.getMessage() == null || exception.getMessage().isBlank()
                ? exception.getClass().getSimpleName()
                : exception.getClass().getSimpleName() + ": " + exception.getMessage();
        if (errorSummary.length() > 500) {
            errorSummary = errorSummary.substring(0, 500);
        }
        String finalError = errorSummary;
        transactionTemplate.executeWithoutResult(status ->
                repository.findById(id).ifPresent(row -> {
                    Instant now = Instant.now();
                    int attempts = row.getAttempts() + 1;
                    row.setAttempts(attempts);
                    row.setStatus(attempts >= MAX_ATTEMPTS ? "FAILED" : "RETRY");
                    row.setNextAttemptAt(now.plusSeconds(
                            Math.min(3600L, 30L * (1L << Math.min(attempts, 6)))));
                    row.setLastError(finalError);
                    row.setUpdatedAt(now);
                    repository.save(row);
                }));
        log.warn("Failed to publish workspace invitation email outbox event {}: {}",
                eventId, finalError);
    }

    private record ClaimedOutboxEvent(UUID id, String eventId, String payload) {
    }
}
