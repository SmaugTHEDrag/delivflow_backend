CREATE TYPE invoice_status AS ENUM ('DRAFT', 'ISSUED', 'VOID');

CREATE TABLE invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    project_id UUID NOT NULL,
    client_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    invoice_number VARCHAR(50),
    status invoice_status NOT NULL DEFAULT 'DRAFT',
    issue_date DATE,
    due_date DATE,
    description TEXT,
    workspace_name_snapshot VARCHAR(160),
    project_name_snapshot VARCHAR(200),
    client_name_snapshot VARCHAR(321),
    client_email_snapshot VARCHAR(320),
    created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    issued_at TIMESTAMPTZ,
    voided_at TIMESTAMPTZ,
    void_reason TEXT,
    CONSTRAINT uq_invoices_workspace_number UNIQUE (workspace_id, invoice_number),
    CONSTRAINT fk_invoices_project_workspace
        FOREIGN KEY (project_id, workspace_id)
        REFERENCES projects(id, workspace_id) ON DELETE RESTRICT,
    CONSTRAINT ck_invoices_due_date
        CHECK (due_date IS NULL OR issue_date IS NULL OR due_date >= issue_date),
    CONSTRAINT ck_invoices_draft
        CHECK (status <> 'DRAFT' OR issued_at IS NULL),
    CONSTRAINT ck_invoices_issued
        CHECK (status <> 'ISSUED'
            OR (invoice_number IS NOT NULL AND issued_at IS NOT NULL AND issue_date IS NOT NULL)),
    CONSTRAINT ck_invoices_void
        CHECK (status <> 'VOID'
            OR (invoice_number IS NOT NULL AND issued_at IS NOT NULL
                AND voided_at IS NOT NULL AND length(btrim(void_reason)) > 0))
);

CREATE INDEX idx_invoices_workspace_status_created
    ON invoices (workspace_id, status, created_at DESC);
CREATE INDEX idx_invoices_workspace_project_created
    ON invoices (workspace_id, project_id, created_at DESC);
CREATE INDEX idx_invoices_client_created
    ON invoices (client_user_id, created_at DESC);

CREATE TABLE invoice_number_sequences (
    workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE RESTRICT,
    year INTEGER NOT NULL,
    last_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (workspace_id, year),
    CONSTRAINT ck_invoice_number_sequences_year
        CHECK (year BETWEEN 2000 AND 9999),
    CONSTRAINT ck_invoice_number_sequences_last
        CHECK (last_number >= 0)
);

CREATE TRIGGER trg_invoices_updated_at
BEFORE UPDATE ON invoices
FOR EACH ROW EXECUTE FUNCTION set_updated_at();
