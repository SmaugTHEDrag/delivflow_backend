-- Allow reusing slugs of archived (soft-deleted) workspaces while enforcing
-- uniqueness across all active workspaces.
ALTER TABLE workspaces
    DROP CONSTRAINT IF EXISTS uq_workspaces_slug;

CREATE UNIQUE INDEX uq_workspaces_slug_active
    ON workspaces (slug)
    WHERE archived_at IS NULL;
