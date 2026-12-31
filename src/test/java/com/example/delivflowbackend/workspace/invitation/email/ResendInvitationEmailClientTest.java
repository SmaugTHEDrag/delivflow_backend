package com.example.delivflowbackend.workspace.invitation.email;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

class ResendInvitationEmailClientTest {
    @Test
    void sendsTemplatedInvitationWithStableIdempotencyKeyAndProperEscaping() {
        InvitationEmailProperties properties = configuredProperties();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ResendInvitationEmailClient client =
                new ResendInvitationEmailClient(properties, JsonMapper.builder().build(), builder);
        InvitationEmailEvent event = new InvitationEmailEvent(
                "event-123",
                UUID.randomUUID(),
                UUID.randomUUID(),
                "member@example.com",
                "A & B \"Studio\" 'VN'",
                "MEMBER",
                Instant.parse("2026-12-31T00:00:00Z"),
                "token",
                "https://app.example/invitations/accept/token?a=1&b=\"2\"");

        server.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer re_test_key"))
                .andExpect(header("Idempotency-Key", event.eventId()))
                .andExpect(jsonPath("$.to[0]").value("member@example.com"))
                .andExpect(jsonPath("$.html").value(org.hamcrest.Matchers.containsString(
                        "A &amp; B &quot;Studio&quot; &#39;VN&#39;")))
                .andExpect(jsonPath("$.html").value(org.hamcrest.Matchers.containsString(
                        "https://app.example/invitations/accept/token?a=1&amp;b=&quot;2&quot;")))
                .andExpect(jsonPath("$.text").value(org.hamcrest.Matchers.containsString(
                        "A & B \"Studio\" 'VN'")))
                .andRespond(withSuccess("{\"id\":\"resend-message-1\"}", MediaType.APPLICATION_JSON));

        assertThat(client.send(event)).isEqualTo("resend-message-1");
        server.verify();
    }

    @Test
    void classifiesPermanent4xxSeparatelyFromRetryable429And5xx() {
        InvitationEmailProperties properties = configuredProperties();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ResendInvitationEmailClient client =
                new ResendInvitationEmailClient(properties, JsonMapper.builder().build(), builder);

        server.expect(requestTo("https://api.resend.com/emails"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY));
        server.expect(requestTo("https://api.resend.com/emails"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo("https://api.resend.com/emails"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> client.send(event()))
                .isInstanceOf(PermanentEmailDeliveryException.class);
        assertThatThrownBy(() -> client.send(event()))
                .isInstanceOf(HttpClientErrorException.TooManyRequests.class)
                .isNotInstanceOf(PermanentEmailDeliveryException.class);
        assertThatThrownBy(() -> client.send(event()))
                .isInstanceOf(HttpServerErrorException.class)
                .isNotInstanceOf(PermanentEmailDeliveryException.class);

        server.verify();
    }

    @Test
    void doesNotCallResendWhenApiKeyIsMissing() {
        InvitationEmailProperties properties = configuredProperties();
        properties.getResend().setApiKey("");
        ResendInvitationEmailClient client =
                new ResendInvitationEmailClient(
                        properties,
                        JsonMapper.builder().build(),
                        RestClient.builder());

        assertThatThrownBy(() -> client.send(event()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("RESEND_API_KEY");
    }

    private InvitationEmailProperties configuredProperties() {
        InvitationEmailProperties properties = new InvitationEmailProperties();
        properties.getResend().setApiKey("re_test_key");
        properties.getResend().setFrom("DelivFlow <noreply@example.com>");
        properties.getResend().setBaseUrl("https://api.resend.com");
        return properties;
    }

    private InvitationEmailEvent event() {
        return new InvitationEmailEvent(
                "event-123",
                UUID.randomUUID(),
                UUID.randomUUID(),
                "member@example.com",
                "Example workspace",
                "MEMBER",
                Instant.parse("2026-12-31T00:00:00Z"),
                "token",
                "https://app.example/invitations/accept/token");
    }
}
