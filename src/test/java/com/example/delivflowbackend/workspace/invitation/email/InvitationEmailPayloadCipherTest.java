package com.example.delivflowbackend.workspace.invitation.email;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvitationEmailPayloadCipherTest {
    private static final String KEY =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Test
    void encryptsAndDecryptsPayloadWithoutPersistingPlaintext() {
        InvitationEmailProperties properties = new InvitationEmailProperties();
        properties.setEncryptionKey(KEY);
        InvitationEmailPayloadCipher cipher = new InvitationEmailPayloadCipher(properties);
        String plaintext = "{\"invitationToken\":\"sensitive-token\"}";

        String encrypted = cipher.encrypt(plaintext);

        assertThat(encrypted).startsWith("v1:").doesNotContain("sensitive-token");
        assertThat(cipher.decrypt(encrypted)).isEqualTo(plaintext);
    }

    @Test
    void roundTripsSerializedInvitationEvent() throws Exception {
        InvitationEmailProperties properties = new InvitationEmailProperties();
        properties.setEncryptionKey(KEY);
        InvitationEmailPayloadCipher cipher = new InvitationEmailPayloadCipher(properties);
        JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
        InvitationEmailEvent event = new InvitationEmailEvent(
                "event-1",
                UUID.randomUUID(),
                UUID.randomUUID(),
                "member@example.com",
                "Workspace",
                "MEMBER",
                Instant.parse("2026-12-31T00:00:00Z"),
                "invitation-token",
                "https://app.example/invitations/accept/invitation-token");

        InvitationEmailEvent restored = mapper.readValue(
                cipher.decrypt(cipher.encrypt(mapper.writeValueAsString(event))),
                InvitationEmailEvent.class);

        assertThat(restored).isEqualTo(event);
    }

    @Test
    void rejectsTamperedPayload() {
        InvitationEmailProperties properties = new InvitationEmailProperties();
        properties.setEncryptionKey(KEY);
        InvitationEmailPayloadCipher cipher = new InvitationEmailPayloadCipher(properties);
        String encrypted = cipher.encrypt("invitation event");

        assertThatThrownBy(() -> cipher.decrypt(encrypted.substring(0, encrypted.length() - 2) + "AA"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requiresEncryptionKeyOnlyWhenPayloadIsUsed() {
        InvitationEmailPayloadCipher cipher =
                new InvitationEmailPayloadCipher(new InvitationEmailProperties());

        assertThatThrownBy(() -> cipher.encrypt("invitation event"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INVITATION_EMAIL_ENCRYPTION_KEY");
    }

    @Test
    void failsFastOnStartupWhenProductionFailFastAndPipelineEnabled() {
        InvitationEmailPayloadCipher cipher =
                new InvitationEmailPayloadCipher(new InvitationEmailProperties(), true, true, false);

        assertThatThrownBy(cipher::validateStartupConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INVITATION_EMAIL_ENCRYPTION_KEY");

        InvitationEmailProperties valid = new InvitationEmailProperties();
        valid.setEncryptionKey(KEY);
        new InvitationEmailPayloadCipher(valid, true, true, true).validateStartupConfiguration();
    }
}
