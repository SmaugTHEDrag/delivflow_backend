CREATE TABLE workspace_invitations (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id        UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    invited_email       VARCHAR(254) NOT NULL,
    invited_role        workspace_role NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    token_hash          VARCHAR(64) NOT NULL,
    invited_by_user_id  UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    accepted_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    expires_at          TIMESTAMPTZ NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    responded_at        TIMESTAMPTZ,
    CONSTRAINT uq_workspace_invitations_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_workspace_invitations_email_nonempty CHECK (length(trim(invited_email)) > 0),
    CONSTRAINT ck_workspace_invitations_status CHECK (
        status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'CANCELLED')
    )
);

CREATE UNIQUE INDEX uq_workspace_invitations_pending_email
    ON workspace_invitations (workspace_id, lower(invited_email))
    WHERE status = 'PENDING';

CREATE INDEX idx_workspace_invitations_workspace_status
    ON workspace_invitations (workspace_id, status, created_at DESC);
