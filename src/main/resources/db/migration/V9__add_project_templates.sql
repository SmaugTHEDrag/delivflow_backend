CREATE TABLE project_templates (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id            UUID NOT NULL REFERENCES workspaces(id) ON DELETE RESTRICT,
    name                    VARCHAR(200) NOT NULL,
    description             TEXT,
    default_project_name    VARCHAR(200) NOT NULL,
    default_project_description TEXT,
    created_by_user_id      UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at              TIMESTAMPTZ,
    CONSTRAINT ck_project_templates_name_nonempty
        CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_project_templates_default_project_name_nonempty
        CHECK (length(btrim(default_project_name)) > 0)
);

CREATE INDEX idx_project_templates_workspace_active_created
    ON project_templates (workspace_id, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE TRIGGER trg_project_templates_updated_at
BEFORE UPDATE ON project_templates
FOR EACH ROW EXECUTE FUNCTION set_updated_at();
