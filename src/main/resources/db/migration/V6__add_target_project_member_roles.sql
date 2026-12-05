-- Additive, backward-compatible project role values.
-- Existing AGENCY_OWNER, AGENCY_MEMBER and CLIENT rows remain unchanged.
ALTER TYPE project_role ADD VALUE IF NOT EXISTS 'ADMIN';
ALTER TYPE project_role ADD VALUE IF NOT EXISTS 'MEMBER';
