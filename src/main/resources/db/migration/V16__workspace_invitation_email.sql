CREATE TABLE workspace_invitation_email_outbox (
    id                  UUID PRIMARY KEY,
    event_id            VARCHAR(64) NOT NULL UNIQUE,
    invitation_id       UUID NOT NULL,
    event_type          VARCHAR(100) NOT NULL,
    payload             TEXT NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts            INTEGER NOT NULL DEFAULT 0,
    next_attempt_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at        TIMESTAMPTZ,
    last_error          TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_invitation_email_outbox_status
        CHECK (status IN ('PENDING', 'RETRY', 'PUBLISHED', 'FAILED', 'SENT'))
);

CREATE INDEX idx_invitation_email_outbox_ready
    ON workspace_invitation_email_outbox (status, next_attempt_at, created_at);

CREATE TABLE workspace_invitation_email_delivery (
    id                  UUID PRIMARY KEY,
    event_id            VARCHAR(64) NOT NULL UNIQUE,
    invitation_id       UUID NOT NULL,
    recipient           VARCHAR(254) NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    resend_message_id   VARCHAR(255),
    attempts            INTEGER NOT NULL DEFAULT 0,
    processing_started_at TIMESTAMPTZ,
    last_error          TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_invitation_email_delivery_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED'))
);

CREATE INDEX idx_invitation_email_delivery_status
    ON workspace_invitation_email_delivery (status, updated_at);
