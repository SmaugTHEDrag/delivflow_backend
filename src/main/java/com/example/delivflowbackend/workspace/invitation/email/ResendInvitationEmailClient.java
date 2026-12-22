package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
public class ResendInvitationEmailClient {
    private final InvitationEmailProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient.Builder restClientBuilder;

    public ResendInvitationEmailClient(
            InvitationEmailProperties properties,
            JsonMapper jsonMapper,
            RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.restClientBuilder = restClientBuilder;
    }

    public String send(InvitationEmailEvent event) {
        String apiKey = properties.getResend().getApiKey();
        String from = properties.getResend().getFrom();
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("RESEND_API_KEY is not configured");
        }
        if (from == null || from.isBlank()) {
            throw new IllegalStateException("RESEND_FROM_EMAIL is not configured");
        }

        String html = renderTemplate("templates/workspace-invitation.html", event);
        String text = renderTemplate("templates/workspace-invitation.txt", event);
        Map<String, Object> request = Map.of(
                "from", from,
                "to", java.util.List.of(event.recipient()),
                "subject", "Invitation to join " + event.workspaceName(),
                "html", html,
                "text", text);

        RestClient restClient = restClientBuilder
                .baseUrl(properties.getResend().getBaseUrl())
                .build();
        String response = restClient.post()
                .uri("/emails")
                .header("Authorization", "Bearer " + apiKey)
                .header("Idempotency-Key", event.eventId())
                .header("Content-Type", "application/json")
                .body(request)
                .retrieve()
                .body(String.class);
        try {
            JsonNode body = jsonMapper.readTree(response);
            JsonNode id = body.get("id");
            if (id == null || id.asString().isBlank()) {
                throw new IllegalStateException("Resend response did not contain a message id");
            }
            return id.asString();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not parse Resend response", exception);
        }
    }

    private String renderTemplate(String resourcePath, InvitationEmailEvent event) {
        try {
            String template = new String(
                    new ClassPathResource(resourcePath).getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8);
            return template
                    .replace("{workspaceName}", escape(event.workspaceName()))
                    .replace("{role}", escape(event.invitedRole()))
                    .replace("{expiresAt}", escape(event.expiresAt().toString()))
                    .replace("{acceptUrl}", escape(event.acceptUrl()));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load email template " + resourcePath, exception);
        }
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
