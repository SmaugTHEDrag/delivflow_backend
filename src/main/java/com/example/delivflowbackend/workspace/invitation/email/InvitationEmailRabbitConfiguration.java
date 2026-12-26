package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InvitationEmailRabbitConfiguration {
    public static final String EVENTS_EXCHANGE = "delivflow.events";
    public static final String INVITATION_EMAIL_QUEUE = "workspace.invitation.email";
    public static final String INVITATION_EMAIL_ROUTING_KEY = "workspace.invitation.email.requested";
    public static final String DEAD_LETTER_EXCHANGE = "delivflow.dlx";
    public static final String INVITATION_EMAIL_DLQ = "workspace.invitation.email.dlq";

    @Bean
    RabbitTemplate invitationEmailRabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMandatory(true);
        return rabbitTemplate;
    }

    @Bean
    TopicExchange invitationEmailEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    DirectExchange invitationEmailDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue invitationEmailQueue() {
        return QueueBuilder.durable(INVITATION_EMAIL_QUEUE)
                .withArgument("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", INVITATION_EMAIL_DLQ)
                .build();
    }

    @Bean
    Queue invitationEmailDlq() {
        return QueueBuilder.durable(INVITATION_EMAIL_DLQ).build();
    }

    @Bean
    Binding invitationEmailBinding(
            TopicExchange invitationEmailEventsExchange,
            Queue invitationEmailQueue) {
        return BindingBuilder.bind(invitationEmailQueue)
                .to(invitationEmailEventsExchange)
                .with(INVITATION_EMAIL_ROUTING_KEY);
    }

    @Bean
    Binding invitationEmailDlqBinding(
            DirectExchange invitationEmailDeadLetterExchange,
            Queue invitationEmailDlq) {
        return BindingBuilder.bind(invitationEmailDlq)
                .to(invitationEmailDeadLetterExchange)
                .with(INVITATION_EMAIL_DLQ);
    }
}
