# Dashboard and Insights

## Status

**Implemented:** workspace/dashboard insight source and frontend pages exist. **Partial:** SQL/performance runtime evidence may be incomplete.

## Responsibilities

- Workspace statistics
- Deliverable insights
- Financial insights
- Workspace activity
- Frontend dashboard and overview pages

## Important source references

- `src/main/java/com/example/delivflowbackend/workspace/service/WorkspaceService.java`
- Workspace insight DTOs under `src/main/java/com/example/delivflowbackend/workspace/dto/`
- Dashboard and workspace overview frontend source under the frontend repository `src/features/workspaces/`
- Relevant repositories and JPA aggregation queries

## Calculation rules

Specific calculation rules must come from the service implementation and tests. Documentation should not invent rounding, historical-currency conversion or mixed-currency behavior beyond source-confirmed code.

## Known limitations

Dashboard and financial query-count/performance behavior requires measured SQL evidence.
