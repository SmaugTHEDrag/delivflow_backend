package com.example.delivflowbackend.common.exception;

/**
 * Thrown when Keycloak cannot be reached or answers with an unexpected error.
 * The internal Keycloak response is never forwarded to the client.
 */
public class KeycloakIntegrationException extends RuntimeException {

    public KeycloakIntegrationException(String message) {
        super(message);
    }

    public KeycloakIntegrationException(String message, Throwable cause) {
        super(message, cause);
    }
}