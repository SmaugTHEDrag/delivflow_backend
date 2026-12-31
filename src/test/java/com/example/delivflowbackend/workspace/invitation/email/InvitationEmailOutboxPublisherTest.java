package com.example.delivflowbackend.workspace.invitation.email;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvitationEmailOutboxPublisherTest {

    @Mock
    private InvitationEmailOutboxRepository repository;
    @Mock
    private RabbitTemplate rabbitTemplate;
    @Mock
    private PlatformTransactionManager transactionManager;

    private InvitationEmailProperties properties;
    private InvitationEmailOutboxPublisher publisher;

    @BeforeEach
    void setUp() {
        properties = new InvitationEmailProperties();
        properties.setOutboxBatchSize(25);
        properties.setOutboxRetentionDays(14);
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        publisher = new InvitationEmailOutboxPublisher(repository, rabbitTemplate, transactionManager, properties);
    }

    @Test
    void claimsBoundedBatchAndPublishesOutsideClaimTransaction() {
        InvitationEmailOutbox row = new InvitationEmailOutbox();
        row.setId(UUID.randomUUID());
        row.setEventId("evt-publish-1");
        row.setInvitationId(UUID.randomUUID());
        row.setEventType("WORKSPACE_INVITATION_CREATED");
        row.setPayload("v1:encrypted");
        row.setStatus("PENDING");
        row.setAttempts(0);
        row.setNextAttemptAt(Instant.now().minusSeconds(5));
        row.setCreatedAt(Instant.now().minusSeconds(10));
        row.setUpdatedAt(Instant.now().minusSeconds(10));

        when(repository.findReadyBatch(any(Instant.class), eq(25))).thenReturn(List.of(row));
        when(repository.findById(row.getId())).thenReturn(Optional.of(row));
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(InvitationEmailRabbitConfiguration.EVENTS_EXCHANGE),
                eq(InvitationEmailRabbitConfiguration.INVITATION_EMAIL_ROUTING_KEY),
                eq("v1:encrypted"),
                any(CorrelationData.class));

        publisher.publishReadyEvents();

        assertThat(row.getStatus()).isEqualTo("PUBLISHED");
        assertThat(row.getAttempts()).isEqualTo(1);
        assertThat(row.getPublishedAt()).isNotNull();
        verify(repository).findReadyBatch(any(Instant.class), eq(25));
    }

    @Test
    void cleanupDeletesCompletedRecordsOlderThanRetentionWindow() {
        when(repository.deleteCompletedBefore(any(Instant.class))).thenReturn(7);

        publisher.cleanupCompletedEvents();

        verify(repository).deleteCompletedBefore(any(Instant.class));
    }
}
