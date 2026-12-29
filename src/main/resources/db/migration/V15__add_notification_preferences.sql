CREATE TABLE notification_preferences (
    user_id                 UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    project_activity        BOOLEAN NOT NULL DEFAULT TRUE,
    deliverable_updates     BOOLEAN NOT NULL DEFAULT TRUE,
    client_reviews          BOOLEAN NOT NULL DEFAULT TRUE,
    invoice_updates         BOOLEAN NOT NULL DEFAULT TRUE,
    workspace_activity      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);
