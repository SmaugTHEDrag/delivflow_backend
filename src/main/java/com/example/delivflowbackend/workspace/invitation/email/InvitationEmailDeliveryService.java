package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class InvitationEmailDeliveryService {
    private static final long PROCESSING_LEASE_SECONDS = 900;
    private final InvitationEmailDeliveryRepository repository;

    public InvitationEmailDeliveryService(
            InvitationEmailDeliveryRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claim(InvitationEmailEvent event) {
        InvitationEmailDelivery delivery =
                repository.findByEventId(event.eventId()).orElse(null);
        Instant now = Instant.now();
        if (delivery == null) {
            delivery = new InvitationEmailDelivery();
            delivery.setId(UUID.randomUUID());
            delivery.setEventId(event.eventId());
            delivery.setInvitationId(event.invitationId());
            delivery.setRecipient(event.recipient());
            delivery.setStatus("PENDING");
            delivery.setAttempts(0);
            delivery.setCreatedAt(now);
        } else if ("SENT".equals(delivery.getStatus())
                || ("PROCESSING".equals(delivery.getStatus())
                && delivery.getProcessingStartedAt() != null
                && delivery.getProcessingStartedAt()
                .isAfter(now.minusSeconds(PROCESSING_LEASE_SECONDS)))) {
            return false;
        }

        delivery.setStatus("PROCESSING");
        delivery.setAttempts(delivery.getAttempts() + 1);
        delivery.setProcessingStartedAt(now);
        delivery.setUpdatedAt(now);
        repository.saveAndFlush(delivery);
        return true;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSent(String eventId, String resendMessageId) {
        repository.findByEventId(eventId).ifPresent(delivery -> {
            delivery.setStatus("SENT");
            delivery.setResendMessageId(resendMessageId);
            delivery.setProcessingStartedAt(null);
            delivery.setLastError(null);
            delivery.setUpdatedAt(Instant.now());
            repository.save(delivery);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(String eventId, String error) {
        repository.findByEventId(eventId).ifPresent(delivery -> {
            delivery.setStatus("FAILED");
            delivery.setProcessingStartedAt(null);
            delivery.setLastError(error);
            delivery.setUpdatedAt(Instant.now());
            repository.save(delivery);
        });
    }
}
