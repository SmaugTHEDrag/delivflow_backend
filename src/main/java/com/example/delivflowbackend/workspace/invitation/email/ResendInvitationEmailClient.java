package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
public class ResendInvitationEmailClient {
    private static final String HTML_TEMPLATE_PATH = "templates/workspace-invitation.html";
    private static final String TEXT_TEMPLATE_PATH = "templates/workspace-invitation.txt";

    private final InvitationEmailProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;
    private final String htmlTemplate;
    private final String textTemplate;

    public ResendInvitationEmailClient(
            InvitationEmailProperties properties,
            JsonMapper jsonMapper,
            RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.restClient = restClientBuilder
                .baseUrl(properties.getResend().getBaseUrl())
                .build();
        this.htmlTemplate = loadTemplate(HTML_TEMPLATE_PATH);
        this.textTemplate = loadTemplate(TEXT_TEMPLATE_PATH);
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

        String html = renderHtmlTemplate(event);
        String text = renderTextTemplate(event);
        Map<String, Object> request = Map.of(
                "from", from,
                "to", java.util.List.of(event.recipient()),
                "subject", "Invitation to join " + sanitizePlainText(event.workspaceName()),
                "html", html,
                "text", text);

        String response;
        try {
            response = restClient.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Idempotency-Key", event.eventId())
                    .header("Content-Type", "application/json")
                    .body(request)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException ex) {
            HttpStatusCode status = ex.getStatusCode();
            if (status.is4xxClientError() && status.value() != 429 && status.value() != 408) {
                throw new PermanentEmailDeliveryException(
                        "Resend rejected invitation email with HTTP " + status.value(), ex);
            }
            throw ex;
        }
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

    private String loadTemplate(String resourcePath) {
        try {
            return new String(
                    new ClassPathResource(resourcePath).getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load email template " + resourcePath, exception);
        }
    }

    private String renderHtmlTemplate(InvitationEmailEvent event) {
        return htmlTemplate
                .replace("{workspaceName}", escapeHtml(event.workspaceName()))
                .replace("{role}", escapeHtml(event.invitedRole()))
                .replace("{expiresAt}", escapeHtml(event.expiresAt().toString()))
                .replace("{acceptUrl}", escapeHtml(event.acceptUrl()));
    }

    private String renderTextTemplate(InvitationEmailEvent event) {
        return textTemplate
                .replace("{workspaceName}", sanitizePlainText(event.workspaceName()))
                .replace("{role}", sanitizePlainText(event.invitedRole()))
                .replace("{expiresAt}", sanitizePlainText(event.expiresAt().toString()))
                .replace("{acceptUrl}", sanitizePlainText(event.acceptUrl()));
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String sanitizePlainText(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\r", " ").replace("\n", " ");
    }
}
