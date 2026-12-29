package com.example.delivflowbackend.workspace.invitation.email;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Component
public class InvitationEmailPayloadCipher {
    private static final String PREFIX = "v1:";
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final InvitationEmailProperties properties;
    private final boolean failFastOnStartup;
    private final boolean pipelineEnabled;

    public InvitationEmailPayloadCipher(InvitationEmailProperties properties) {
        this(properties, false, false, false);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public InvitationEmailPayloadCipher(
            InvitationEmailProperties properties,
            @Value("${app.invitation-email.fail-fast-encryption-key:false}") boolean failFastOnStartup,
            @Value("${app.invitation-email.outbox-publisher.enabled:true}") boolean outboxPublisherEnabled,
            @Value("${app.invitation-email.consumer.enabled:true}") boolean consumerEnabled) {
        this.properties = properties;
        this.failFastOnStartup = failFastOnStartup;
        this.pipelineEnabled = outboxPublisherEnabled || consumerEnabled;
    }

    @PostConstruct
    void validateStartupConfiguration() {
        if (failFastOnStartup && pipelineEnabled) {
            key();
        }
    }

    public String encrypt(String plaintext) {
        SecretKeySpec secretKey = key();
        try {
            byte[] nonce = new byte[NONCE_LENGTH];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = new byte[nonce.length + ciphertext.length];
            System.arraycopy(nonce, 0, encrypted, 0, nonce.length);
            System.arraycopy(ciphertext, 0, encrypted, nonce.length, ciphertext.length);
            return PREFIX + Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not encrypt invitation email payload", exception);
        }
    }

    public String decrypt(String encryptedPayload) {
        if (encryptedPayload == null || !encryptedPayload.startsWith(PREFIX)) {
            throw new IllegalArgumentException("Invalid invitation email payload format");
        }
        try {
            byte[] encrypted = Base64.getDecoder().decode(encryptedPayload.substring(PREFIX.length()));
            if (encrypted.length <= NONCE_LENGTH) {
                throw new IllegalArgumentException("Invalid invitation email payload length");
            }
            byte[] nonce = Arrays.copyOfRange(encrypted, 0, NONCE_LENGTH);
            byte[] ciphertext = Arrays.copyOfRange(encrypted, NONCE_LENGTH, encrypted.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Could not decrypt invitation email payload", exception);
        }
    }

    private SecretKeySpec key() {
        String encodedKey = properties.getEncryptionKey();
        if (encodedKey == null || encodedKey.isBlank()) {
            throw new IllegalStateException(
                    "INVITATION_EMAIL_ENCRYPTION_KEY must be configured before creating invitations");
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "INVITATION_EMAIL_ENCRYPTION_KEY must be a Base64-encoded 32-byte key",
                    exception);
        }
        if (key.length != 32) {
            throw new IllegalStateException(
                    "INVITATION_EMAIL_ENCRYPTION_KEY must be a Base64-encoded 32-byte key");
        }
        return new SecretKeySpec(key, "AES");
    }
}
