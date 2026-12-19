# API Reference

## Status

**Implemented:** REST controllers, request DTOs and OpenAPI/SpringDoc dependencies exist.

## Source of truth

The source-of-truth route inventory is controller mappings; SpringDoc/OpenAPI may also expose the runtime API. This document intentionally avoids duplicating generated DTO schemas.

## Controller areas

| Area | Controller |
|---|---|
| Authentication/profile | `auth/controller/AuthController.java`, `CurrentUserController.java` |
| Workspaces/projects/members | `workspace/controller/WorkspaceController.java` |
| Invitations | `workspace/controller/WorkspaceInvitationController.java` |
| Project templates | `projecttemplate/controller/ProjectTemplateController.java` |
| Deliverables/activity | `deliverable/controller/DeliverableController.java` |
| Notifications | `deliverable/controller/NotificationController.java` |
| Notification preferences | `notification/controller/NotificationPreferencesController.java` |
| Invoices/payments/PDF | `invoice/controller/InvoiceController.java` |
| Application users | `user/controller/UserController.java` |

## Access and response conventions

Protected routes use bearer JWT authentication unless explicitly configured otherwise. Cookie-authenticated refresh/logout mutations require CSRF. Validation and application exceptions should follow [Validation and errors](validation-errors.md).

## Generated API documentation

The application includes SpringDoc OpenAPI; runtime `/v3/api-docs` and Swagger UI availability depend on the running configuration and security rules.
