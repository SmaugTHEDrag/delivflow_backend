# Deliverables and Workflow

## Status

**Implemented:** deliverable, version, comment and decision APIs/source exist. **Not implemented:** no Task Management module.

## Deliverable states

The deliverable status enum contains:

- DRAFT
- IN_REVIEW
- CHANGES_REQUESTED
- APPROVED
- ARCHIVED

Version status also exists separately.

## Responsibilities

- Create/update/list/get deliverables
- Submit deliverables
- List/create comments
- Record approval/change-request decisions
- List project activity

## Important source references

- `src/main/java/com/example/delivflowbackend/deliverable/controller/DeliverableController.java`
- `src/main/java/com/example/delivflowbackend/deliverable/service/DeliverableService.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/Deliverable.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/DeliverableStatus.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/DeliverableVersion.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/Approval.java`
- `src/test/java/com/example/delivflowbackend/deliverable/`

## Known limitations

- Workflow transition rules and authorization should be read from the service and verified with tests.
- No task-management entities or module are implemented.
