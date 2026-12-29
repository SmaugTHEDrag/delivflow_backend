package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;

/**
 * Thrown when the email provider rejects a request with a permanent 4xx error
 * (such as invalid recipient, unverified domain, or invalid API key) that
 * should be dead-lettered immediately instead of retried.
 */
public class PermanentEmailDeliveryException extends AmqpRejectAndDontRequeueException {
    public PermanentEmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
