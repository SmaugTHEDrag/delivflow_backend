 <div align="center">

<img src="https://res.cloudinary.com/duipncbaq/image/upload/v1798643807/logo_in_title_n6jnbq.webp" width="120" alt="DelivFlow logo" />

# DelivFlow

### Manage projects. Deliver better.

**One workspace for projects, collaboration, deliverables, and business operations.**

A unified project and workspace management platform designed for freelancers and small agencies to manage client relationships, coordinate project execution, review deliverables, and organize business operations through one centralized environment.

[Backend Repository](https://github.com/SmaugTHEDrag/delivflow_backend) · [Frontend Repository](https://github.com/SmaugTHEDrag/delivflow_frontend)

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-Backend-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-Strict-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)

**Product · Collaboration · Project Delivery · Business Operations**

</div>

---

# Table of Contents

- [01. Overview](#01-overview)
- [02. Problem Statement](#02-problem-statement)
- [03. Product Vision & Goals](#03-product-vision--goals)
- [04. Target Users](#04-target-users)
- [05. Core Product Concepts](#05-core-product-concepts)
- [06. Features & Capabilities](#06-features--capabilities)
- [07. Business Workflows](#07-business-workflows)
- [08. System Architecture](#08-system-architecture)
- [09. Frontend Architecture](#09-frontend-architecture)
- [10. Backend Architecture](#10-backend-architecture)
- [11. Authentication & Authorization](#11-authentication--authorization)
- [12. Data Management](#12-data-management)
- [13. API Design](#13-api-design)
- [14. Technology Stack](#14-technology-stack)
- [15. Infrastructure & Integrations](#15-infrastructure--integrations)
- [16. Repository Structure](#16-repository-structure)
- [17. Getting Started](#17-getting-started)
- [18. Environment Configuration](#18-environment-configuration)
- [19. Development Guidelines](#19-development-guidelines)
- [20. Testing & Quality Assurance](#20-testing--quality-assurance)
- [21. Deployment Architecture](#21-deployment-architecture)
- [22. Security Architecture](#22-security-architecture)
- [23. Reliability & Performance](#23-reliability--performance)
- [24. Troubleshooting](#24-troubleshooting)
- [25. Project Status](#25-project-status)
- [26. Contributing](#26-contributing)
- [27. License](#27-license)

---

# 01. Overview

**DelivFlow** is a project and workspace management application built to simplify the way freelancers and small agencies collaborate with their clients.

It provides a centralized environment for organizing workspaces, managing project memberships, coordinating deliverables, reviewing submissions, tracking collaboration activity, and handling invoices and payment records.

Instead of distributing essential business workflows across multiple disconnected applications, DelivFlow brings project execution and client collaboration into a unified platform.

## Product Vision

> Make client collaboration more organized, transparent, and manageable — from workspace creation to project delivery and financial tracking.

## What DelivFlow Provides

| Product Area | Description |
|---|---|
| Workspace Management | Organize teams, members, and client relationships |
| Project Management | Create and manage independent client projects |
| Membership Management | Control workspace and project participation |
| Deliverable Management | Submit, version, and review project outputs |
| Collaboration | Coordinate feedback, comments, and review decisions |
| Activity Tracking | Maintain visibility into relevant project events |
| Notifications | Keep users informed about important events |
| Invoicing | Organize invoices and financial records |
| Payment Tracking | Maintain payment records associated with invoices |
| Insights | Provide visibility into workspace and project activity |

## Product Philosophy

DelivFlow is built around a simple principle:

**Project execution and client collaboration should exist within the same operational environment.**

The platform focuses on:

- Centralized project information.
- Clearly defined membership responsibilities.
- Controlled access to client information.
- Traceable deliverable submissions and reviews.
- Organized collaboration history.
- Connected project and financial workflows.

---

# 02. Problem Statement

Freelancers and small agencies frequently manage client relationships through multiple disconnected applications.

Project discussions, file submissions, review decisions, team responsibilities, invoices, and payment records may exist in different systems.

This creates several operational challenges.

### Fragmented Collaboration

Project information is distributed across communication platforms, file-sharing services, and project management tools.

Team members and clients may struggle to find the latest information.

### Unclear Responsibilities

Workspace administration and project-level participation are often treated as the same permission scope.

This makes it difficult to maintain clear responsibilities when an agency manages multiple clients.

### Disorganized Deliverables

Deliverable submissions, revisions, feedback, and review decisions require a consistent structure.

Without traceable history, teams may lose visibility into which version was submitted or reviewed.

### Limited Project Visibility

Teams need to understand:

- What work has been submitted.
- Which deliverables require attention.
- What decisions have been recorded.
- What activities have occurred.
- Which information each member is authorized to access.

### Disconnected Business Operations

Project execution and financial operations are often managed independently.

Invoices and payment records become harder to associate with the relevant client work.

### Administrative Overhead

Managing several workspaces, projects, and client relationships increases operational complexity as an agency grows.

DelivFlow addresses these problems by providing a unified application for essential project and business workflows.

---

# 03. Product Vision & Goals

## 3.1 Product Vision

Build a centralized workspace where freelancers and agencies can manage client projects, coordinate collaboration, and maintain visibility into their delivery operations.

## 3.2 Product Goals

| Goal | Description |
|---|---|
| Centralization | Bring essential client workflows into one application |
| Organization | Structure collaboration around workspaces and projects |
| Accountability | Maintain clear membership and permission boundaries |
| Transparency | Preserve activity and review history |
| Reliability | Protect data through backend validation and authorization |
| Efficiency | Reduce unnecessary coordination between disconnected tools |
| Maintainability | Keep the application modular and manageable |

## 3.3 Product Scope

DelivFlow focuses on:

- Workspace and membership management.
- Project organization.
- Deliverable submissions and reviews.
- Collaboration and activity tracking.
- Notifications.
- Invoicing and payment records.
- Workspace and project insights.

**Out of scope:** DelivFlow does not implement a separate Task Management module.

---

# 04. Target Users

## Freelancers

Freelancers can organize multiple client relationships and manage project delivery through a centralized workspace.

Typical needs:

- Organizing client projects.
- Submitting deliverables.
- Managing revisions.
- Receiving client feedback.
- Tracking invoices and payments.

## Small Agencies

Agencies can coordinate internal members and external clients across multiple projects.

Typical needs:

- Managing workspace membership.
- Organizing project participation.
- Controlling project permissions.
- Reviewing deliverables.
- Monitoring project activity.
- Managing business operations.

## Clients

Clients participate in projects through explicitly authorized access.

Typical needs:

- Accessing assigned projects.
- Reviewing submitted deliverables.
- Providing feedback.
- Following review decisions.
- Viewing relevant project activity.

## Workspace Owners & Administrators

Workspace administrators maintain workspace organization and membership.

Typical needs:

- Managing workspace members.
- Sending invitations.
- Organizing projects.
- Managing administrative operations.
- Maintaining workspace-level access control.

---

# 05. Core Product Concepts

Understanding the core concepts is essential to understanding DelivFlow's architecture.

## 5.1 Workspace

A Workspace is the organizational boundary for a team or agency.

It provides a shared environment for:

- Workspace members.
- Workspace administration.
- Projects.
- Client collaboration.
- Workspace-level information.

A workspace can contain multiple projects.

## 5.2 Workspace Membership

Workspace Membership represents a user's participation in a workspace.

It defines workspace-level access and administrative responsibilities.

Workspace membership is separate from project membership.

## 5.3 Project

A Project represents a specific unit of client work within a workspace.

A project provides the context for:

- Project participants.
- Deliverables.
- Review activity.
- Comments and decisions.
- Project-related information.

## 5.4 Project Membership

Project Membership represents a user's participation in an individual project.

A user's project role determines their project-level capabilities.

Project membership does not automatically grant workspace administration privileges.

## 5.5 Deliverable

A Deliverable represents a project output that can be submitted, reviewed, and tracked.

A deliverable may have associated versions, comments, and review decisions.

## 5.6 Invoice

An Invoice represents a financial document associated with business operations.

It contains invoice information and line items.

## 5.7 Payment

A Payment represents a payment record associated with an invoice.

Payment records support financial tracking and historical visibility.

## 5.8 Activity

Activity represents relevant events occurring within authorized workspace and project contexts.

It provides historical visibility into collaboration and application operations.

---

# 06. Features & Capabilities

## 6.1 Workspace Management

Workspace Management provides the organizational foundation of DelivFlow.

### Capabilities

- Create and manage workspaces.
- Maintain workspace information.
- Manage workspace memberships.
- Support workspace-level roles.
- Invite users to participate.
- Control administrative operations.
- Restrict operations on archived workspaces.

### Membership Administration

Workspace membership operations must respect role-based authorization.

Important rules include:

- Only authorized members can perform administrative operations.
- Workspace membership changes must respect ownership constraints.
- The last workspace OWNER must not be removed or demoted.
- Removing workspace membership must also prevent unauthorized effective project access.

## 6.2 Invitations

Invitations support controlled onboarding into a workspace.

### Invitation Capabilities

- Create workspace invitations.
- Deliver invitation emails.
- Accept invitations.
- Decline invitations.
- Cancel pending invitations.
- Resend invitations.
- Maintain invitation status.

### Invitation Integrity

Invitation handling must account for:

- Expired invitations.
- Previously pending invitations.
- Duplicate membership.
- Existing workspace owners.
- Archived workspaces.
- Unauthorized invitation operations.

Invitation tokens are sensitive credentials and must not be exposed through ordinary API responses.

## 6.3 Project Management

Project Management organizes work within a workspace.

### Capabilities

- Create projects.
- Update project information.
- Manage project membership.
- Assign project-level roles.
- Maintain project-specific access boundaries.
- Organize projects using templates where authorized.

### Project Isolation

Project permissions must be evaluated independently from workspace administration.

An administrator's workspace privileges must not be confused with project-specific participation rules.

## 6.4 Project Templates

Project templates provide reusable structures for project creation.

Capabilities include:

- Managing available templates.
- Retrieving template information.
- Using templates during project setup.
- Restricting template administration according to permissions.

Template access must follow the actual backend authorization rules.

## 6.5 Deliverable Management

Deliverables represent the outputs of project work.

### Deliverable Creation

- Create deliverables within projects.
- Maintain deliverable information.
- Associate deliverables with their project context.
- Restrict access to authorized project participants.

### Version Management

- Submit new versions.
- Maintain version history.
- Preserve historical submission information.
- Associate review activity with relevant versions.

### Review & Feedback

- Review submitted work.
- Record review decisions.
- Maintain comments and feedback.
- Preserve review history.

### Access Control

- Enforce project membership checks.
- Restrict unauthorized deliverable access.
- Apply client-specific visibility rules.
- Prevent access to draft information where prohibited.

### Conceptual Workflow

```mermaid
flowchart TD
    A["Create Deliverable"] --> B["Submit Version"]
    B --> C["Review Submission"]
    C --> D{"Review Decision"}
    D -->|Changes Requested| E["Prepare New Version"]
    E --> B
    D -->|Approved| F["Approved Deliverable"]
```

*Conceptual workflow only. Actual statuses and allowed transitions are determined by the implementation.*

## 6.6 Comments & Decisions

Collaboration features provide contextual communication around project work.

Capabilities include:

- Deliverable-related comments.
- Review feedback.
- Decision records.
- Activity visibility.
- Permission-aware access.

Comments and decisions must remain associated with their authorized project context.

## 6.7 Activity Tracking

Activity tracking provides visibility into relevant application events.

### Capabilities

- Workspace activity.
- Project activity.
- Deliverable-related events.
- Review-related activity.
- Role-aware activity visibility.
- Historical activity information.

Sensitive information must not become visible simply because an event appears in an activity feed.

## 6.8 Notifications

Notifications communicate relevant application events to users.

### Capabilities

- In-app notifications.
- Read and unread status.
- Bulk notification updates.
- Notification preferences.
- Activity-related notifications.

Notification visibility must respect user access and recipient boundaries.

## 6.9 Invoicing

Invoicing supports financial operations associated with client projects.

### Capabilities

- Create invoices.
- Update invoice information.
- Manage invoice line items.
- Calculate monetary values.
- Track invoice status.
- Generate invoice PDF documents.

### Financial Integrity

Invoice calculations must preserve monetary precision.

DelivFlow uses VND as its primary documented currency.

Historical data must not be silently reinterpreted when currency assumptions change.

## 6.10 Payment Management

Payment Management maintains payment records associated with invoices.

### Capabilities

- Record payments.
- Retrieve payment history.
- Associate payments with invoices.
- Track payment-related activity.
- Apply access restrictions to financial records.

### Data Visibility

Financial information must be filtered according to the user's authorized role and project context.

## 6.11 Dashboard & Insights

Dashboard and insights features provide an overview of relevant business activity.

Potential information areas include:

- Workspace statistics.
- Project activity.
- Deliverable insights.
- Relevant invoice information.
- Payment-related information.

Displayed information must respect authorization and data-isolation requirements.

---

# 07. Business Workflows

The following diagrams describe the major conceptual workflows supported by DelivFlow. Exact status names and transition rules must follow backend implementation.

## 7.1 Workspace Onboarding

```mermaid
flowchart TD
    A["Workspace Created"] --> B["Manage Workspace"]
    B --> C["Invite Member"]
    C --> D["Invitation Delivered"]
    D --> E{"Invitation Response"}
    E -->|Accepted| F["Membership Established"]
    E -->|Declined| G["Invitation Declined"]
    E -->|Expired| H["Invitation Expired"]
    F --> I["Member Can Access Authorized Workspace"]
```

## 7.2 Project Collaboration

```mermaid
flowchart TD
    A["Workspace"] --> B["Create Project"]
    B --> C["Configure Project"]
    C --> D["Manage Project Membership"]
    D --> E["Project Collaboration"]
    E --> F["Submit Deliverables"]
    F --> G["Review Work"]
    G --> H["Record Decisions"]
    H --> I["Track Project Activity"]
```

## 7.3 Deliverable Review

```mermaid
flowchart TD
    A["Deliverable Created"] --> B["Version Submitted"]
    B --> C["Authorized Review"]
    C --> D{"Review Result"}
    D -->|Revision Required| E["New Version"]
    E --> B
    D -->|Approved| F["Review Completed"]
```

## 7.4 Invoice & Payment

```mermaid
flowchart TD
    A["Create Invoice"] --> B["Add Line Items"]
    B --> C["Calculate Totals"]
    C --> D["Generate Invoice"]
    D --> E["Track Invoice Status"]
    E --> F["Record Payment"]
    F --> G["Maintain Payment History"]
```

---

# 08. System Architecture

DelivFlow uses a separate frontend/backend architecture.

The frontend is responsible for user interaction and client-side state.

The backend is responsible for business logic, identity validation, authorization, persistence, and external integrations.

## 8.1 High-Level Architecture

```mermaid
flowchart TB
    USER["Freelancers / Agency Members / Clients"]

    subgraph FRONTEND["Frontend Application"]
        REACT["React 19"]
        ROUTER["React Router 7"]
        REDUX["Redux Toolkit"]
        RTK["RTK Query"]
        ZOD["Zod Validation"]
    end

    subgraph BACKEND["Backend Application - Modular Monolith"]
        API["Spring Boot REST API"]
        SECURITY["Security & Authorization"]
        WORKSPACE["Workspace & Membership"]
        PROJECT["Project Management"]
        DELIVERABLE["Deliverables & Reviews"]
        BUSINESS["Invoices & Payments"]
        ACTIVITY["Activity & Notifications"]
    end

    subgraph INFRA["Infrastructure"]
        KC["Keycloak"]
        DB[("PostgreSQL")]
        REDIS["Redis"]
        MQ["RabbitMQ"]
        RESEND["Resend"]
    end

    USER --> REACT
    REACT --> ROUTER
    REACT --> REDUX
    REDUX --> RTK
    RTK --> API
    REACT --> ZOD

    REACT -.-> KC

    API --> SECURITY
    SECURITY --> KC

    API --> WORKSPACE
    API --> PROJECT
    API --> DELIVERABLE
    API --> BUSINESS
    API --> ACTIVITY

    WORKSPACE --> DB
    PROJECT --> DB
    DELIVERABLE --> DB
    BUSINESS --> DB
    ACTIVITY --> DB

    API -.-> REDIS
    API -.-> MQ
    MQ -.-> RESEND
```

## 8.2 Architectural Characteristics

| Characteristic | Design |
|---|---|
| Application Architecture | Separate frontend and backend |
| Backend Deployment Unit | Modular Monolith |
| Frontend | React SPA |
| Backend API | Spring Boot REST |
| Identity Provider | Keycloak |
| Primary Database | PostgreSQL |
| Schema Management | Flyway |
| Caching | Redis |
| Messaging | RabbitMQ |
| Email Integration | Resend |

External integrations are environment-dependent.

---

# 09. Frontend Architecture

The frontend is built using React and TypeScript.

It separates UI rendering, feature logic, application state, API communication, and validation.

## 9.1 Core Responsibilities

- Application navigation.
- Page rendering.
- Authentication-related UI behavior.
- Route protection.
- Workspace and project interfaces.
- Form handling.
- API communication.
- State management.
- Input validation.
- Error handling.

## 9.2 State Management

Redux Toolkit provides application state management.

RTK Query handles API data fetching and caching.

The frontend should distinguish between:

- Authentication state.
- Application UI state.
- Server-managed data.
- Form state.

Access tokens are maintained in application memory rather than persistent browser storage.

## 9.3 API Integration

The frontend communicates with the Spring Boot API through configured API services.

API integration is responsible for:

- Request construction.
- Authentication headers.
- Response handling.
- Error normalization.
- Data caching.
- Query invalidation.
- Pagination parameters.

## 9.4 Form Validation

Zod is used for runtime validation of supported frontend data structures.

Frontend validation improves user experience but does not replace backend validation.

## 9.5 Role-Aware Interfaces

The frontend can adapt navigation and available actions based on the current user's permissions.

However, UI restrictions are not security boundaries.

The backend must independently validate every protected operation.

---

# 10. Backend Architecture

The backend is a Java-based Modular Monolith implemented using Spring Boot.

## 10.1 Core Responsibilities

- REST API handling.
- Business logic.
- Request validation.
- Identity token validation.
- Authorization.
- Database persistence.
- Transaction management.
- Event and activity processing.
- Notification management.
- External service integrations.

## 10.2 Modular Monolith

The application keeps related business responsibilities within one backend deployment unit.

Conceptually, the main business areas include:

| Domain | Responsibility |
|---|---|
| Identity Integration | Keycloak integration and authenticated user context |
| Workspace | Workspace information and administration |
| Membership | Workspace and project membership |
| Projects | Project lifecycle and organization |
| Deliverables | Deliverable submissions and versions |
| Reviews | Comments and review decisions |
| Activity | Activity records and visibility |
| Notifications | Notification delivery and read status |
| Invoicing | Invoice information and calculations |
| Payments | Payment records and history |
| Templates | Reusable project structures |

These are conceptual domains, not a claim about exact Java package names.

## 10.3 Backend Layering

The backend follows separation of responsibilities between API handling, business operations, persistence, and integration.

Typical responsibilities include:

- Controllers: HTTP request and response handling.
- Services: Business rules and transaction boundaries.
- Repositories: Data access.
- Entities: Persistent domain representation.
- DTOs: API input and output contracts.
- Security components: Identity and authorization enforcement.
- Configuration: Infrastructure and runtime integration.

Exact package structure should be referenced from the backend source tree.

## 10.4 Transaction Management

Database operations that must remain consistent should be executed within appropriate transaction boundaries.

Important areas include:

- Workspace membership changes.
- Invitation lifecycle.
- Invoice calculations.
- Payment records.
- Deliverable review decisions.
- Outbox event processing.

---

# 11. Authentication & Authorization

Security separates user identity from application permissions.

## 11.1 Identity Provider

Keycloak acts as the identity provider.

It is responsible for identity-related authentication.

The backend uses Spring Security OAuth2 Resource Server to validate JWT access tokens.

## 11.2 Authentication Flow

```mermaid
sequenceDiagram
    participant U as User
    participant FE as React Frontend
    participant KC as Keycloak
    participant API as Spring Boot
    participant DB as PostgreSQL

    U->>FE: Open application
    FE->>KC: Start authentication
    KC-->>FE: Authentication result
    FE->>FE: Maintain access token in memory
    FE->>API: Send authorized API request
    API->>API: Validate JWT
    API->>API: Resolve application permissions
    API->>DB: Execute authorized operation
    DB-->>API: Return data
    API-->>FE: API response
    FE-->>U: Render authorized content
```

## 11.3 Token Handling

| Item | Strategy |
|---|---|
| Identity Provider | Keycloak |
| Access Token | Application memory |
| Refresh Token | HttpOnly cookie |
| API Authentication | Bearer access token |
| Token Validation | Spring Security OAuth2 Resource Server |
| Persistent Browser Token Storage | Not used for authentication tokens |

Refresh and logout behavior must follow the actual authentication implementation.

## 11.4 Workspace Roles

| Role | Responsibility |
|---|---|
| OWNER | Workspace ownership and highest workspace authority |
| ADMIN | Workspace administration |
| MEMBER | Standard workspace participation |

## 11.5 Project Roles

Project roles are scoped to individual projects.

The application distinguishes agency-side and client-side participation.

The exact project role enumeration must be taken from the backend role definitions.

## 11.6 Permission Boundaries

DelivFlow maintains separate workspace and project permission scopes.

Important authorization rules:

1. Workspace permissions must not automatically imply every project permission.
2. Project membership must not grant workspace administration.
3. The backend must authorize resource access.
4. Workspace membership removal must prevent continued effective project access where required.
5. CLIENT access must be restricted to authorized project information.
6. Draft deliverables must respect client visibility rules.
7. Financial information must be filtered by authorization.
8. Administrative actions must validate the actor's role.

## 11.7 Authorization Model

```mermaid
flowchart TD
    USER["Authenticated User"]
    USER --> WS["Workspace Context"]
    USER --> PROJECT["Project Context"]

    WS --> WROLE["Workspace Role"]
    PROJECT --> PROLE["Project Role"]

    WROLE --> WACCESS["Workspace Permissions"]
    PROLE --> PACCESS["Project Permissions"]

    WACCESS --> WRESOURCE["Workspace Resources"]
    PACCESS --> PRESOURCE["Project Resources"]

    WRESOURCE --> RESULT["Authorized Access"]
    PRESOURCE --> RESULT
```

---

# 12. Data Management

## 12.1 PostgreSQL

PostgreSQL is the primary relational database.

It stores application business data and supports transactional workflows.

## 12.2 Database Separation

The infrastructure uses separate databases for the application and Keycloak.

| Database | Responsibility |
|---|---|
| `delivflow` | Application business data |
| `keycloak` | Keycloak identity persistence |

This separation keeps application business data independent from identity-provider persistence.

## 12.3 Conceptual Data Relationships

```mermaid
erDiagram
    USER ||--o{ WORKSPACE_MEMBERSHIP : participates
    WORKSPACE ||--o{ WORKSPACE_MEMBERSHIP : contains
    WORKSPACE ||--o{ PROJECT : organizes
    PROJECT ||--o{ PROJECT_MEMBERSHIP : contains
    USER ||--o{ PROJECT_MEMBERSHIP : participates
    PROJECT ||--o{ DELIVERABLE : contains
    DELIVERABLE ||--o{ DELIVERABLE_VERSION : has
    DELIVERABLE ||--o{ REVIEW_DECISION : receives
    PROJECT ||--o{ INVOICE : associated_with
    INVOICE ||--o{ INVOICE_ITEM : contains
    INVOICE ||--o{ PAYMENT : records
```

*Conceptual illustration only. Verify actual entity names, cardinalities, and optional relationships against JPA entities and migrations before treating this diagram as the definitive database schema.*

## 12.4 Flyway Migration Strategy

Flyway manages database schema evolution.

Migration guidelines:

- Use versioned migrations.
- Keep migration history consistent.
- Never modify migrations already applied to shared environments.
- Add new migrations for schema changes.
- Validate constraints against PostgreSQL.
- Test important migrations against a real PostgreSQL instance.

## 12.5 Data Integrity

Important data integrity areas include:

- Workspace membership uniqueness.
- Invitation lifecycle consistency.
- Project membership authorization.
- Deliverable version history.
- Invoice monetary precision.
- Payment record consistency.
- Foreign-key relationships.
- Transaction boundaries.

## 12.6 Financial Precision

DelivFlow uses VND as its primary documented currency.

Monetary values must preserve database precision and application-level calculation consistency.

Historical currency information must not be silently reinterpreted.

---

# 13. API Design

The backend exposes REST APIs consumed by the React frontend.

## 13.1 API Responsibilities

The API provides operations for:

- Authentication integration.
- Workspace management.
- Membership management.
- Invitations.
- Projects.
- Project templates.
- Deliverables.
- Comments and decisions.
- Activity.
- Notifications.
- Invoices.
- Payments.
- Dashboard and insights.

## 13.2 Request Lifecycle

```mermaid
flowchart TD
    A["HTTP Request"] --> B["Security Filter Chain"]
    B --> C["JWT Validation"]
    C --> D["Controller"]
    D --> E["Request Validation"]
    E --> F["Authorization"]
    F --> G["Service Layer"]
    G --> H["Repository Layer"]
    H --> I["PostgreSQL"]
    I --> J["Response Mapping"]
    J --> K["HTTP Response"]
```

## 13.3 API Design Principles

- Clear resource boundaries.
- Explicit request and response DTOs.
- Server-side validation.
- Centralized error handling.
- Role-aware authorization.
- Consistent pagination conventions.
- Database transaction integrity.

## 13.4 Pagination

Paginated endpoints should use consistent request parameters where supported.

Typical concepts:

| Parameter | Purpose |
|---|---|
| `page` | Requested page index |
| `size` | Number of records |
| Maximum Size | Server-enforced upper limit |

The actual supported endpoint parameters and defaults are defined by the implementation.

## 13.5 Error Handling

API errors should communicate failures without exposing sensitive implementation details.

Common error categories include:

- Authentication failures.
- Authorization failures.
- Validation failures.
- Missing resources.
- Business rule violations.
- External integration failures.
- Unexpected server errors.

## 13.6 API Documentation

API documentation availability depends on the active Spring profile and security configuration.

Production access to Swagger/OpenAPI must follow the production security policy.

---

# 14. Technology Stack

## Frontend

| Technology | Purpose |
|---|---|
| React 19 | User interface |
| TypeScript | Static type safety |
| Vite 8 | Development and build tooling |
| Tailwind CSS | Styling |
| Redux Toolkit | Application state |
| RTK Query | API fetching and caching |
| React Router 7 | Navigation |
| Zod | Runtime validation |

## Backend

| Technology | Purpose |
|---|---|
| Java 21 | Runtime |
| Spring Boot | Backend framework |
| Spring Security | Security framework |
| OAuth2 Resource Server | JWT validation |
| Spring Data JPA | Data access |
| Hibernate | ORM |
| PostgreSQL 17 | Relational persistence |
| Flyway | Schema migrations |
| Keycloak | Identity management |
| Maven | Build and dependency management |

## Infrastructure

| Technology | Purpose |
|---|---|
| Docker | Containerization |
| Redis | Caching |
| RabbitMQ | Asynchronous messaging |
| Resend | Email delivery |
| GitHub Actions | CI/CD |
| Cloudflare Workers | Frontend hosting target |
| Oracle Cloud Infrastructure | VM hosting target |

The table describes the technology choices and integration targets. It does not guarantee that every service is currently deployed or operational.

---

# 15. Infrastructure & Integrations

## 15.1 PostgreSQL

Stores application data and Keycloak identity data in separate databases.

## 15.2 Redis

Redis supports caching and related application workflows.

Configuration includes:

- Connection settings.
- TLS support.
- Connection timeouts.
- Cache behavior.

## 15.3 RabbitMQ

RabbitMQ supports asynchronous messaging.

The backend includes an outbox-based processing approach for relevant delivery workflows.

### Outbox Processing

```mermaid
flowchart TD
    A["Business Transaction"] --> B["Persist Business Data"]
    B --> C["Persist Outbox Event"]
    C --> D["Commit Transaction"]
    D --> E["Claim Ready Batch"]
    E --> F["Publish Message"]
    F --> G{"Broker Confirmation"}
    G -->|Confirmed| H["Mark Event Sent"]
    G -->|Failed| I["Schedule Retry"]
    I --> E
```

The outbox approach helps coordinate database state and message publication while allowing failed deliveries to be retried.

## 15.4 Resend

Resend provides transactional email delivery integration.

The backend supports email delivery workflows associated with application operations.

## 15.5 Keycloak

Keycloak manages identity authentication.

The backend validates JWT access tokens and applies application-specific authorization independently.

## 15.6 Infrastructure Security

External services should use:

- TLS where supported.
- Environment-based credentials.
- Restricted network exposure.
- Least-privilege access.
- Connection timeouts.
- Appropriate failure handling.

---

# 16. Repository Structure

DelivFlow consists of two independent repositories.

```text
DelivFlow/
│
├── delivflow_backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   │       └── db/migration/
│   │   └── test/
│   ├── .github/
│   ├── Dockerfile
│   ├── pom.xml
│   └── README.md
│
└── delivflow_frontend/
    ├── src/
    │   ├── app/
    │   ├── components/
    │   ├── features/
    │   ├── services/
    │   └── ...
    ├── public/
    ├── .github/
    ├── package.json
    ├── vite.config.ts
    └── README.md
```

*Illustrative structure. Refer to the repositories for the exact current directory layout.*

## Backend Repository

[delivflow_backend](https://github.com/SmaugTHEDrag/delivflow_backend)

Contains:

- Spring Boot application.
- REST API.
- Business logic.
- Security configuration.
- Persistence layer.
- Flyway migrations.
- External integrations.
- Backend tests.
- Container configuration.

## Frontend Repository

[delivflow_frontend](https://github.com/SmaugTHEDrag/delivflow_frontend)

Contains:

- React application.
- Feature modules.
- UI components.
- Routing.
- Redux state management.
- RTK Query services.
- Authentication-related UI.
- Frontend tests.
- Build and deployment configuration.

---

# 17. Getting Started

The frontend and backend are developed independently.

## 17.1 Prerequisites

| Requirement | Version |
|---|---|
| Java | 21 |
| Node.js | 22.15.0 or newer |
| npm | Compatible with lockfile |
| PostgreSQL | 17 |
| Keycloak | Compatible configured instance |
| Docker | For container-based workflows |
| Docker Compose | For Compose-based workflows |

Redis and RabbitMQ may also be required depending on the active application configuration.

## 17.2 Clone Repositories

```bash
git clone https://github.com/SmaugTHEDrag/delivflow_backend.git

git clone https://github.com/SmaugTHEDrag/delivflow_frontend.git
```

## 17.3 Backend Setup

Navigate to the backend repository:

```bash
cd delivflow_backend
```

Review the configuration files and environment examples.

Prepare the required database and external service configuration.

### Run Backend

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

### Package Backend

```bash
./mvnw clean package
```

## 17.4 Frontend Setup

Navigate to the frontend repository:

```bash
cd delivflow_frontend
```

Install dependencies:

```bash
npm ci
```

Create the local environment configuration using the provided environment example.

Start the development server:

```bash
npm run dev
```

## 17.5 Local Connectivity Checklist

Before testing the application, verify:

- PostgreSQL is reachable.
- Application database exists.
- Keycloak is running.
- Required realm and client configuration exists.
- Backend environment variables are configured.
- Frontend API URL points to the backend.
- CORS permits the frontend origin.
- Authentication redirect URIs are configured.
- Redis and RabbitMQ are available if required.
- Email configuration is available for email-related testing.

---

# 18. Environment Configuration

Environment configuration differs between local development, testing, staging, and production.

Never commit credentials or sensitive values.

## 18.1 Backend Configuration Categories

| Category | Purpose |
|---|---|
| Database | PostgreSQL connection |
| Security | JWT issuer and audience |
| Keycloak | Identity integration |
| CORS | Allowed frontend origins |
| Cookies | Refresh-token cookie configuration |
| Redis | Cache connection and TLS |
| RabbitMQ | Messaging connection and TLS |
| Email | Resend API configuration |
| Encryption | Invitation payload encryption |
| Server | Port and application profile |
| Logging | Application logging configuration |

## 18.2 Frontend Configuration Categories

| Category | Purpose |
|---|---|
| API Base URL | Backend API endpoint |
| Authentication Mode | Authentication implementation mode |
| Keycloak URL | Identity provider |
| Realm | Keycloak realm |
| Client ID | Frontend client identifier |
| Redirect URI | Authentication callback |
| Other Vite Variables | Environment-specific configuration |

Use the actual `.env.example` files and configuration classes as the authoritative source for exact variable names.

## 18.3 Secret Management

Sensitive values must be stored in secure environment configuration.

Examples include:

- Database passwords.
- Keycloak client secrets where applicable.
- Redis credentials.
- RabbitMQ credentials.
- Email API keys.
- Encryption keys.
- Signing-related configuration.

Never place these values in README files, source code, Git commits, or public issue reports.

---

# 19. Development Guidelines

## 19.1 Engineering Principles

### Separation of Responsibilities

Keep API handling, business logic, persistence, and infrastructure integration separate.

### Maintainability

Prefer clear, cohesive modules over unnecessary abstraction.

### Security First

Validate permissions on the backend and protect sensitive information.

### Data Integrity

Use transactions, database constraints, and versioned migrations appropriately.

### Performance

Prefer pagination, bounded queries, batch operations, and efficient data access.

### Reliability

Handle external service failures and asynchronous processing safely.

### Simplicity

Preserve the Modular Monolith architecture and avoid unnecessary distributed complexity.

## 19.2 Backend Development

When modifying backend features:

1. Identify the responsible business domain.
2. Inspect existing controllers and services.
3. Review DTOs and validation rules.
4. Check repository queries.
5. Verify transaction boundaries.
6. Review authorization behavior.
7. Add or update tests.
8. Create new migrations when necessary.

## 19.3 Frontend Development

When modifying frontend features:

1. Identify the relevant feature module.
2. Review existing components.
3. Inspect API service definitions.
4. Verify TypeScript types.
5. Maintain form validation.
6. Handle loading and error states.
7. Respect role-aware UI behavior.
8. Add or update tests.

## 19.4 Cross-Repository Changes

Frontend and backend changes must remain compatible.

When an API contract changes:

- Update the corresponding frontend service.
- Update request and response types.
- Review error handling.
- Review pagination behavior.
- Review authorization assumptions.
- Test the integration.

---

# 20. Testing & Quality Assurance

Testing validates application behavior and protects important business rules.

## 20.1 Backend Testing

The backend uses Maven and the configured testing framework.

Run all tests:

```bash
./mvnw test
```

Package the application:

```bash
./mvnw clean package
```

### Testing Areas

- Service-level business logic.
- Controller behavior.
- Security configuration.
- Authorization rules.
- Data isolation.
- Invoice calculations.
- Invitation lifecycle.
- Outbox processing.
- PDF generation.
- Database integration.

### PostgreSQL Integration Tests

PostgreSQL integration tests require a compatible PostgreSQL instance and the appropriate test configuration.

### Testcontainers

Docker/Testcontainers tests require an accessible Docker engine.

Tests skipped due to unavailable infrastructure must not be treated as successful integration verification.

## 20.2 Frontend Testing

Install dependencies:

```bash
npm ci
```

TypeScript validation:

```bash
npm run typecheck
```

Lint:

```bash
npm run lint
```

Tests:

```bash
npm test
```

Production build:

```bash
npm run build
```

### Testing Areas

- Component behavior.
- Form validation.
- API integration.
- Error handling.
- Role-aware rendering.
- Authentication-related behavior.
- Pagination.
- Confirmation dialogs.
- Invoice PDF download behavior.

## 20.3 CI/CD Quality Gates

Before merging, verify:

- Backend tests pass.
- Required PostgreSQL integration tests execute.
- Required Testcontainers tests execute.
- Frontend typecheck passes.
- Frontend lint passes.
- Frontend tests pass.
- Frontend production build succeeds.
- No unexpected test skips remain.
- Database migrations are compatible.

---

# 21. Deployment Architecture

DelivFlow uses independently deployable frontend and backend applications.

## 21.1 Deployment Overview

```mermaid
flowchart TB
    USER["Users"]

    CF["Cloudflare Workers"]
    VM["Application VM"]
    CADDY["Reverse Proxy / HTTPS"]

    BACKEND["Spring Boot"]
    KEYCLOAK["Keycloak"]

    NEON[("Neon PostgreSQL")]
    REDIS["Upstash Redis"]
    RABBIT["CloudAMQP"]
    EMAIL["Resend"]

    USER --> CF
    USER --> CADDY

    CADDY --> BACKEND
    CADDY --> KEYCLOAK

    VM --> CADDY
    BACKEND --> NEON
    KEYCLOAK --> NEON
    BACKEND --> REDIS
    BACKEND --> RABBIT
    RABBIT --> EMAIL
```

*This represents the intended staging architecture, not proof that every service is deployed or operational.*

## 21.2 Frontend Deployment

The frontend hosting target is Cloudflare Workers.

Important considerations:

- Production API endpoint.
- Authentication configuration.
- Environment variables.
- Build configuration.
- Routing behavior.
- Preview and production deployment settings.

## 21.3 Backend Deployment

The backend is containerized using Docker.

Important considerations:

- Java 21 runtime.
- Production Spring profile.
- Container memory limits.
- Runtime port configuration.
- Database connectivity.
- External service TLS.
- Health probes.
- Application logs.

## 21.4 Identity Provider Deployment

Keycloak runs as an independent identity provider.

Important considerations:

- Public HTTPS hostname.
- Correct issuer configuration.
- Persistent PostgreSQL database.
- Production hostname settings.
- Resource limits.
- Realm and client configuration.

## 21.5 Managed Services

The architecture uses managed services for selected infrastructure responsibilities.

| Service | Responsibility |
|---|---|
| Neon | PostgreSQL |
| Upstash | Redis |
| CloudAMQP | RabbitMQ |
| Resend | Email delivery |

## 21.6 Production Readiness

Production readiness requires successful verification of:

- Authentication and refresh flows.
- Authorization and resource isolation.
- PostgreSQL integration tests.
- External service connectivity.
- TLS and HTTPS.
- Cookie security.
- Runtime memory usage.
- Monitoring and recovery procedures.
- Backup and restoration procedures.

A successful local build alone is not sufficient evidence of production readiness.

---

# 22. Security Architecture

Security is a core requirement of DelivFlow.

## 22.1 Authentication

- Keycloak-backed identity.
- JWT access-token validation.
- Backend authentication enforcement.

## 22.2 Authorization

- Workspace-level roles.
- Project-level roles.
- Server-side resource checks.
- Role-aware data filtering.
- Client data isolation.

## 22.3 Browser Security

- Access tokens held in memory.
- Refresh tokens handled through HttpOnly cookies.
- Secure cookie configuration in production.
- CSRF protection for applicable cookie-authenticated operations.
- Explicit CORS origins.

## 22.4 Database Security

- Environment-based credentials.
- Database separation.
- Versioned migrations.
- Parameterized queries through the persistence layer.
- Data integrity constraints.

## 22.5 Infrastructure Security

- HTTPS.
- TLS-enabled external connections.
- Restricted administrative ports.
- Secrets management.
- Non-root container execution where configured.

## 22.6 Sensitive Data

Sensitive values must never be exposed through:

- API responses.
- Application logs.
- Public documentation.
- Git commits.
- Client-visible error messages.

Security-sensitive changes should include both successful-access and denied-access tests.

---

# 23. Reliability & Performance

DelivFlow includes engineering measures to improve reliability and resource efficiency.

## 23.1 Database Efficiency

- Pagination for supported list operations.
- Bounded batch processing.
- Efficient repository queries.
- Transaction management.
- Appropriate database connection limits.

## 23.2 Asynchronous Processing

The outbox-based processing approach separates business transactions from message publication.

This helps avoid holding database locks during external broker communication.

## 23.3 Resource Management

The application must account for:

- JVM memory usage.
- Database connection pools.
- Redis timeouts.
- RabbitMQ connection failures.
- PDF generation workloads.
- Background processing.

## 23.4 Failure Handling

External service failures should not cause uncontrolled resource consumption.

Important considerations:

- Connection timeouts.
- Retry limits.
- Bounded processing batches.
- Error classification.
- Logging.
- Recovery behavior.

## 23.5 Monitoring

Deployment environments should monitor:

- Application availability.
- Health endpoints.
- Memory utilization.
- CPU utilization.
- Database connections.
- Background job failures.
- Message delivery failures.
- Error rates.

---

# 24. Troubleshooting

## Backend Cannot Connect to PostgreSQL

Check:

- Database hostname.
- Port.
- Database name.
- Username and password.
- TLS configuration.
- Network access.
- Connection pool settings.

## JWT Issuer Validation Fails

Check:

- Keycloak hostname.
- Realm name.
- Issuer URL.
- Backend JWT configuration.
- Public versus internal hostname consistency.
- HTTPS configuration.

The token issuer must match the configured issuer.

## Frontend Authentication Fails

Check:

- Keycloak client configuration.
- Redirect URI.
- Allowed web origins.
- Frontend authentication mode.
- API URL.
- Browser cookie behavior.

## CORS Errors

Check:

- Backend allowed origins.
- Credential support.
- HTTP versus HTTPS.
- Cookie configuration.
- Preflight request behavior.

## Redis Connection Errors

Check:

- Redis endpoint.
- Credentials.
- TLS requirements.
- Connection timeout.
- Network availability.

## RabbitMQ Connection Errors

Check:

- Broker hostname.
- Port.
- Virtual host.
- Username and password.
- TLS configuration.
- Queue configuration.

## Email Delivery Failures

Check:

- Resend API configuration.
- Sender verification.
- API connectivity.
- Email payload configuration.
- Outbox processing logs.

## Integration Tests Are Skipped

Check:

- Required environment variables.
- PostgreSQL availability.
- Docker engine availability.
- Test profile configuration.
- CI service dependencies.

Skipped integration tests must be investigated before declaring the corresponding integration verified.

---

# 25. Project Status

DelivFlow is under active development and staging validation.

## Implemented Product Areas

- Workspace management.
- Workspace membership.
- Invitation workflows.
- Project management.
- Project membership.
- Deliverable management.
- Version and review workflows.
- Comments and decisions.
- Activity tracking.
- Notifications.
- Invoicing.
- Payment records.
- Invoice PDF generation.
- Keycloak-backed authentication.
- Role-based authorization.

## Technical Improvements

- Production-oriented configuration.
- PostgreSQL integration testing.
- Bounded outbox processing.
- Pagination and query optimization.
- Client data isolation.
- Frontend error handling.
- Role-aware navigation.
- CI validation.

## Ongoing Verification

- Complete GitHub CI validation.
- PostgreSQL integration verification in CI.
- Testcontainers verification.
- Live cloud connectivity.
- End-to-end authentication testing.
- Staging deployment validation.
- Runtime memory measurements.
- Performance testing.
- Production operational readiness.

<blockquote>
<strong>Project Status: Active Development / Staging Validation</strong>

DelivFlow is not yet declared production-ready. Production readiness depends on successful integration, security, infrastructure, and operational verification.
</blockquote>

---

# 26. Contributing

Contributions should follow the project's architecture and engineering principles.

## Contribution Guidelines

1. Review the relevant repository.
2. Understand the existing implementation.
3. Keep changes focused.
4. Preserve existing architectural boundaries.
5. Add tests for new behavior.
6. Verify authorization and data isolation.
7. Preserve database migration history.
8. Update documentation when behavior changes.
9. Run relevant quality checks.
10. Follow the repository's agreed Git workflow.

## Code Quality Expectations

- Clear naming.
- Cohesive responsibilities.
- Minimal unnecessary abstraction.
- Explicit validation.
- Consistent error handling.
- Secure authorization.
- Maintainable tests.
- Accurate documentation.

## Repository Boundaries

Backend and frontend remain independent Git repositories.

Changes affecting both applications should maintain compatible API contracts.

---

# 27. License

No project-level open-source license has been verified.

Until an official license is added, the licensing status remains unconfirmed.


<div align="center">
</div>