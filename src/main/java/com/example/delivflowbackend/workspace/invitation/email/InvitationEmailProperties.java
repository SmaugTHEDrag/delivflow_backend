package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.invitation-email")
public class InvitationEmailProperties {
    private String acceptUrlTemplate =
            "http://localhost:5173/invitations/accept/{token}";
    private long outboxPollDelayMs = 5000;
    private int outboxBatchSize = 50;
    private int outboxRetentionDays = 30;
    private String encryptionKey = "";
    private Resend resend = new Resend();

    public String getAcceptUrlTemplate() {
        return acceptUrlTemplate;
    }

    public void setAcceptUrlTemplate(String acceptUrlTemplate) {
        this.acceptUrlTemplate = acceptUrlTemplate;
    }

    public long getOutboxPollDelayMs() {
        return outboxPollDelayMs;
    }

    public void setOutboxPollDelayMs(long outboxPollDelayMs) {
        this.outboxPollDelayMs = outboxPollDelayMs;
    }

    public int getOutboxBatchSize() {
        return outboxBatchSize;
    }

    public void setOutboxBatchSize(int outboxBatchSize) {
        this.outboxBatchSize = outboxBatchSize;
    }

    public int getOutboxRetentionDays() {
        return outboxRetentionDays;
    }

    public void setOutboxRetentionDays(int outboxRetentionDays) {
        this.outboxRetentionDays = outboxRetentionDays;
    }

    public String getEncryptionKey() {
        return encryptionKey;
    }

    public void setEncryptionKey(String encryptionKey) {
        this.encryptionKey = encryptionKey;
    }

    public Resend getResend() {
        return resend;
    }

    public void setResend(Resend resend) {
        this.resend = resend;
    }

    public static class Resend {
        private String baseUrl = "https://api.resend.com";
        private String apiKey = "";
        private String from = "";

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }
    }
}
