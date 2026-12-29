# Workspaces and Projects

## Status

**Implemented:** workspace/project entities, services, controllers and member management are present.

## Workspaces

Workspace operations include creation, listing/detail access, updates, archiving, statistics, insights and activity. Active workspace membership is required for protected workspace access.

Workspace OWNER/ADMIN roles manage workspace members. Ownership cannot be assigned or changed through normal member management.

## Projects

Projects belong to workspaces and have separate project members/roles. Workspace OWNER/ADMIN or authorized project-manager roles may manage projects and project membership according to service checks.

Removing a workspace member deletes that user's project memberships for the workspace.

## Important source references

- `src/main/java/com/example/delivflowbackend/workspace/controller/WorkspaceController.java`
- `src/main/java/com/example/delivflowbackend/workspace/service/WorkspaceService.java`
- `src/main/java/com/example/delivflowbackend/workspace/entity/Workspace.java`
- `src/main/java/com/example/delivflowbackend/workspace/entity/WorkspaceMember.java`
- `src/main/java/com/example/delivflowbackend/project/service/ProjectCreationService.java`
- `src/main/java/com/example/delivflowbackend/project/entity/Project.java`
- `src/main/java/com/example/delivflowbackend/project/entity/ProjectMember.java`
- `src/test/java/com/example/delivflowbackend/workspace/service/WorkspaceServiceTest.java`

## Known limitations

- Complete controller-level workspace/project permission matrix remains incomplete.
- Cross-workspace and cross-project HTTP IDOR coverage should not be inferred from unit tests alone.
