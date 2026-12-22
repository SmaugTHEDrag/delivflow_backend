package com.example.delivflowbackend.workspace.invitation.email;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InvitationEmailDeliveryServiceTest {
    private final InvitationEmailDeliveryRepository repository =
            mock(InvitationEmailDeliveryRepository.class);
    private final InvitationEmailDeliveryService service =
            new InvitationEmailDeliveryService(repository);

    @Test
    void preventsConcurrentProcessingOfTheSameEvent() {
        InvitationEmailDelivery delivery = delivery("PROCESSING", Instant.now());
        when(repository.findByEventId("event-1")).thenReturn(Optional.of(delivery));

        assertThat(service.claim(event())).isFalse();
    }

    @Test
    void reclaimsProcessingRecordAfterWorkerLeaseExpires() {
        InvitationEmailDelivery delivery =
                delivery("PROCESSING", Instant.now().minusSeconds(901));
        when(repository.findByEventId("event-1")).thenReturn(Optional.of(delivery));

        assertThat(service.claim(event())).isTrue();

        verify(repository).saveAndFlush(delivery);
        assertThat(delivery.getStatus()).isEqualTo("PROCESSING");
        assertThat(delivery.getAttempts()).isEqualTo(2);
        assertThat(delivery.getProcessingStartedAt()).isAfter(Instant.now().minusSeconds(2));
    }

    @Test
    void allowsRetryAfterRecordedDeliveryFailure() {
        InvitationEmailDelivery delivery = delivery("FAILED", null);
        when(repository.findByEventId("event-1")).thenReturn(Optional.of(delivery));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.claim(event())).isTrue();

        assertThat(delivery.getAttempts()).isEqualTo(2);
        assertThat(delivery.getProcessingStartedAt()).isNotNull();
    }

    private InvitationEmailDelivery delivery(String status, Instant processingStartedAt) {
        InvitationEmailDelivery delivery = new InvitationEmailDelivery();
        delivery.setId(UUID.randomUUID());
        delivery.setEventId("event-1");
        delivery.setInvitationId(UUID.randomUUID());
        delivery.setRecipient("member@example.com");
        delivery.setStatus(status);
        delivery.setAttempts(1);
        delivery.setProcessingStartedAt(processingStartedAt);
        return delivery;
    }

    private InvitationEmailEvent event() {
        return new InvitationEmailEvent(
                "event-1",
                UUID.randomUUID(),
                UUID.randomUUID(),
                "member@example.com",
                "workspace",
                "MEMBER",
                Instant.now(),
                "token",
                "https://example.test/accept");
    }
}
