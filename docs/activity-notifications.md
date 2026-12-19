# Activity and Notifications

## Status

- **Implemented:** project and workspace activity-log APIs, user notification APIs and notification-preference APIs are present.
- **Partially implemented:** notification preferences influence some notification creation paths, but no complete external-delivery workflow is documented as production-operational.
- **Not verified:** production delivery, retry, retention and external channel behavior should not be assumed from the data model alone.

## Overview

Activity and notifications serve different purposes:

- **Activity** records auditable project or workspace events and exposes them through project/workspace APIs.
- **Notifications** are user-targeted in-app records with read/unread state.
- **Notification preferences** control whether certain categories are sent for a user's notification creation paths.

The notification subsystem includes `IN_APP` and `EMAIL` channel values, but the implemented notification APIs and entities should not be interpreted as proof that email delivery is operational.

## Activity

### Project activity

The project activity endpoint is:

```http
GET /api/workspaces/{workspaceId}/projects/{projectId}/activity
```

The backend resolves the workspace/project and returns activity logs for the project. `ActivityLog` records include:

- Acting user, where available
- Workspace and project
- Action
- Entity type
- Entity ID
- JSON metadata
- Creation timestamp
- Optional request ID

Project activity is also filtered for client actors. Certain private or draft-related actions and revisions are not exposed to clients.

### Workspace activity

The workspace activity endpoint is:

```http
GET /api/workspaces/{workspaceId}/activity
```

Workspace activity is returned as activity-log entries associated with the workspace. Workspace activity loading is limited in the repository/service path. Client filtering follows the workspace activity rules and excludes selected project/deliverable/draft activity.

### Activity response

Activity responses include:

- Activity ID
- User ID and display name, when available
- Avatar URL, when available
- Action
- Entity type
- Entity ID
- Metadata
- Creation timestamp

Workspace and project activity APIs are protected and require the relevant workspace/project authorization enforced by the service layer.

## Notifications

### Notification API

The notification API is rooted at `/api/notifications`:

| Method | Route | Purpose |
|---|---|---|
| `GET` | `/api/notifications` | List notifications for the authenticated user |
| `GET` | `/api/notifications/summary` | Return unread count |
| `PATCH` | `/api/notifications/{notificationId}/read` | Mark one notification read |
| `POST` | `/api/notifications/read-all` | Mark all notifications for the user read |

All routes require an authenticated bearer identity. Notification lookup is user-scoped:

- A notification can be read only when its ID belongs to the authenticated user.
- Mark-all-read applies to notifications returned for that user.

### Notification data

The `Notification` entity contains:

- Recipient user
- Channel
- Status
- Type
- Title
- Optional body
- Optional reference type/ID
- Optional workspace/project IDs
- Creation time
- Read time
- Sent time
- Last error

Relevant enums include:

- `NotificationChannel`: `IN_APP`, `EMAIL`
- `NotificationStatus`: `PENDING`, `SENT`, `FAILED`, `READ`, `DISMISSED`

The notification controller and response mapping expose in-app notification records. The presence of `EMAIL`, `SENT`, `FAILED` and `lastError` fields is not sufficient evidence that an email delivery worker or external sender is fully implemented and operational.

### List and summary behavior

Notifications are retrieved for the authenticated user and ordered by creation time descending. The summary is:

```json
{
  "unreadCount": 0
}
```

Unread status is derived from `readAt == null`. Marking a notification read sets `readAt` and changes status to `READ`; already-read notifications are not rewritten.

### Read-all behavior

Mark-all-read sets `readAt` and status `READ` for unread notifications belonging to the authenticated user, then saves the notification set.

## Notification preferences

### API

Notification preferences are available at:

```http
GET  /api/notification-preferences
PATCH /api/notification-preferences
```

Both routes require authentication and operate on the authenticated user's preferences.

### Preference categories

| Preference | Purpose |
|---|---|
| `projectActivity` | Project activity notifications |
| `deliverableUpdates` | Deliverable update notifications |
| `clientReviews` | Client review/decision notifications |
| `invoiceUpdates` | Invoice/payment notifications |
| `workspaceActivity` | Workspace activity notifications |

When preferences do not yet exist, the service returns in-memory defaults with all five values set to `true`. A PATCH creates or updates the preference record. PATCH fields are optional; omitted fields remain unchanged.

Example request:

```json
{
  "deliverableUpdates": false,
  "clientReviews": true
}
```

Example response:

```json
{
  "projectActivity": true,
  "deliverableUpdates": false,
  "clientReviews": true,
  "invoiceUpdates": true,
  "workspaceActivity": true
}
```

## Preference application

Notification creation paths consult preferences in `DeliverableService`:

- Types containing `DELIVERABLE` use `deliverableUpdates`.
- Types containing `COMMENT`, `APPROVAL` or `REVIEW` use `clientReviews`.
- Types containing `PROJECT` use `projectActivity`.
- Types containing `INVOICE` or `PAYMENT` use `invoiceUpdates`.
- Types containing `WORKSPACE` use `workspaceActivity`.

If preference data is unavailable or no preference row exists, notification creation defaults to sending. Some notification creation paths also have separate exact-role or recipient-selection rules.

Preferences should not be described as controlling every notification in the application unless the relevant notification creation path is confirmed to call the preference logic.

## Important source references

- `src/main/java/com/example/delivflowbackend/deliverable/controller/NotificationController.java`
- `src/main/java/com/example/delivflowbackend/deliverable/controller/DeliverableController.java`
- `src/main/java/com/example/delivflowbackend/deliverable/service/DeliverableService.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/ActivityLog.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/Notification.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/NotificationChannel.java`
- `src/main/java/com/example/delivflowbackend/deliverable/entity/NotificationStatus.java`
- `src/main/java/com/example/delivflowbackend/deliverable/repository/ActivityLogRepository.java`
- `src/main/java/com/example/delivflowbackend/deliverable/repository/NotificationRepository.java`
- `src/main/java/com/example/delivflowbackend/notification/controller/NotificationPreferencesController.java`
- `src/main/java/com/example/delivflowbackend/notification/service/NotificationPreferencesService.java`
- `src/main/java/com/example/delivflowbackend/notification/entity/NotificationPreferences.java`
- `src/main/java/com/example/delivflowbackend/notification/dto/UpdateNotificationPreferencesRequest.java`
- `src/test/java/com/example/delivflowbackend/notification/`

## Tests

Existing notification-preferences test coverage includes:

- Service behavior for default and existing preferences
- Repository persistence
- Authenticated GET/PATCH endpoint behavior

Notification API list/read/read-all behavior should be covered or verified separately for complete evidence.

## Known limitations

- External email delivery and background notification processing are not established solely by enum/entity fields.
- Notification and activity authorization, filtering and delivery behavior require module-specific tests for complete verification.
- Production delivery, retry, retention and operational monitoring should not be claimed from source alone.
