# Authorization and Access Control

## Status

**Implemented:** service-layer membership and role checks are present. **Partial:** the complete HTTP operation-by-role matrix has not been established.

## Roles

Workspace roles:

- OWNER
- ADMIN
- MEMBER

Project roles:

- ADMIN
- MEMBER
- AGENCY_OWNER
- AGENCY_MEMBER
- CLIENT

Workspace roles and project roles are separate; a project role does not grant workspace administration.

## Workspace authorization

Workspace operations generally require active workspace membership. OWNER/ADMIN roles manage members and workspace operations according to the service rules.

The workspace owner cannot be removed or demoted through the member-management methods. Removal of a workspace member deletes its effective project memberships.

## Project authorization

Workspace OWNER/ADMIN and authorized project managers receive project-management capabilities according to service checks. Workspace MEMBER access to projects may depend on active project assignment.

## Important source references

- `src/main/java/com/example/delivflowbackend/workspace/controller/WorkspaceController.java`
- `src/main/java/com/example/delivflowbackend/workspace/controller/WorkspaceInvitationController.java`
- `src/main/java/com/example/delivflowbackend/workspace/service/WorkspaceService.java`
- `src/main/java/com/example/delivflowbackend/workspace/entity/WorkspaceRole.java`
- `src/main/java/com/example/delivflowbackend/project/entity/ProjectRole.java`
- `src/main/java/com/example/delivflowbackend/project/service/ProjectCreationService.java`
- `src/test/java/com/example/delivflowbackend/workspace/service/WorkspaceServiceTest.java`
- `src/test/java/com/example/delivflowbackend/security/SecurityAuthorizationTest.java`

## Sensitive modules

Controller authorization should be verified for workspaces/projects, invitations, deliverables, invoices/payments and project templates. Existing tests cover selected cases but do not establish every operation-by-role combination.
