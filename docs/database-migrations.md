# Database and Flyway

## Status

**Implemented:** Flyway and PostgreSQL/JPA source are present. **Partial:** normal test runs and production upgrade/runtime evidence must be distinguished.

## Migration policy

- Flyway migrations are under `src/main/resources/db/migration/`.
- Migrations V1–V15 are currently present.
- Applied migrations must not be rewritten or edited.
- Forward migrations should be used for later schema changes.
- Migration tests should use an isolated PostgreSQL database, never existing development/shared databases.

## Schema areas

Source and migrations cover:

- Users/local profiles
- Workspaces/memberships
- Projects/project members
- Project templates
- Deliverables/versions/comments/approvals/activity
- Notifications/preferences
- Invoices/items/payments/sequences
- Invitations

## Important source references

- `src/main/resources/db/migration/`
- `src/main/java/com/example/delivflowbackend/*/entity/`
- `src/main/java/com/example/delivflowbackend/*/repository/`
- PostgreSQL-gated test source under `src/test/java/com/example/delivflowbackend/`

No dedicated Phase 11 PostgreSQL runner or test Compose file is present in the current backend checkout.

## Currency

V13 introduces `currency_code`, backfills existing rows USD and defaults new rows VND. This must not be described as historical currency conversion.
