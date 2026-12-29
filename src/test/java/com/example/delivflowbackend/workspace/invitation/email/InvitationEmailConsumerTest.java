package com.example.delivflowbackend.workspace.invitation.email;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvitationEmailConsumerTest {

    @Mock
    private InvitationEmailDeliveryService deliveryService;
    @Mock
    private ResendInvitationEmailClient resendClient;
    @Mock
    private InvitationEmailOutboxRepository outboxRepository;
    @Mock
    private InvitationEmailPayloadCipher payloadCipher;

    private JsonMapper jsonMapper;
    private InvitationEmailConsumer consumer;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();
        consumer = new InvitationEmailConsumer(
                jsonMapper, deliveryService, resendClient, outboxRepository, payloadCipher);
    }

    @Test
    void doesNotRegressSentDeliveryToFailedWhenOutboxUpdateThrows() {
        InvitationEmailEvent event = sampleEvent();
        String json = jsonMapper.writeValueAsString(event);
        when(payloadCipher.decrypt("ciphertext")).thenReturn(json);
        when(deliveryService.claim(any(InvitationEmailEvent.class))).thenReturn(true);
        when(resendClient.send(any(InvitationEmailEvent.class))).thenReturn("resend-1");
        when(outboxRepository.findByEventId(event.eventId())).thenThrow(new RuntimeException("DB blip"));

        consumer.consume("ciphertext");

        verify(deliveryService).markSent(event.eventId(), "resend-1");
        verify(deliveryService, never()).markFailed(anyString(), anyString());
    }

    @Test
    void deadLettersPermanentProviderErrorWithoutRetrying() {
        InvitationEmailEvent event = sampleEvent();
        String json = jsonMapper.writeValueAsString(event);
        when(payloadCipher.decrypt("ciphertext")).thenReturn(json);
        when(deliveryService.claim(any(InvitationEmailEvent.class))).thenReturn(true);
        when(resendClient.send(any(InvitationEmailEvent.class)))
                .thenThrow(new PermanentEmailDeliveryException("Resend rejected with HTTP 422", null));
        when(outboxRepository.findByEventId(event.eventId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> consumer.consume("ciphertext"))
                .isInstanceOf(PermanentEmailDeliveryException.class);

        verify(deliveryService).markFailed(eq(event.eventId()), anyString());
        verify(deliveryService, never()).markSent(anyString(), anyString());
    }

    private InvitationEmailEvent sampleEvent() {
        return new InvitationEmailEvent(
                "evt-1",
                UUID.randomUUID(),
                UUID.randomUUID(),
                "member@example.com",
                "Studio",
                "MEMBER",
                Instant.now().plusSeconds(3600),
                "raw-token",
                "https://app.example/invitations/accept/raw-token");
    }
}
