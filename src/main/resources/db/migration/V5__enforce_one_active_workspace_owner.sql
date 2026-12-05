-- Enforce the MVP single-owner rule at the database level.
CREATE UNIQUE INDEX uq_workspace_owner_active
    ON workspace_members (workspace_id)
    WHERE role = 'OWNER' AND status = 'ACTIVE';
