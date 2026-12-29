# DelivFlow

DelivFlow is a project and workspace management application for freelancers and small agencies. It brings workspace collaboration, projects, deliverables, activity, notifications, and invoicing into a shared working environment.

## Project Overview

DelivFlow supports agency/client collaboration through workspaces, projects, memberships, deliverables, reviews, invoices, and payment records. The product is designed around role-based access and separate workspace and project permissions.

## Problem Statement

Freelancers and small agencies often coordinate files, approvals, invoices, and client communications across several disconnected tools. DelivFlow aims to provide one focused application for project execution and business tracking.

## Solution

DelivFlow combines workspace and project management with deliverable workflows, activity and notification views, and invoice/payment management. Keycloak provides identity; the backend validates identity tokens and applies application authorization; PostgreSQL stores application profiles and business data.

## Target Users

- Freelancers managing client projects
- Small agencies coordinating work and project members
- Clients reviewing deliverables and project financials
- Workspace owners and administrators

## Key Features

- Workspace creation and membership
- Separate workspace and project roles
- Project templates and project management
- Deliverables, versions, comments and review decisions
- Activity logs and in-app notifications
- Notification preferences
- Invoice, invoice-item and payment management
- PDF invoice export
- Dashboard and workspace insights
- Keycloak-backed authentication

The repository does not implement a Task Management module.

## Technology Stack

### Application
- React 19
- TypeScript
- Vite
- Tailwind CSS
- Redux Toolkit and RTK Query
- React Router
- Zod

### Backend
- Java 21
- Spring Boot
- Spring Security OAuth2 Resource Server
- PostgreSQL
- Flyway
- JPA/Hibernate
- Keycloak

## High-Level System Architecture

The React frontend communicates with the Spring Boot REST backend. The backend validates Keycloak-issued JWT access tokens and applies workspace/project authorization. PostgreSQL stores local profiles and application business data. Flyway manages the database schema.

```text
React Frontend -> Spring Boot REST API -> PostgreSQL
                       |
                       -> Keycloak
```

Refresh-token handling is cookie-based; access tokens are intended to remain in application memory. The exact security and cookie configuration should be confirmed against the repository configuration and deployment environment.

## Repository Overview

- `delivflowbackend`: Spring Boot API, persistence, Flyway migrations and backend tests
- `delivflow-frontend`: React/TypeScript client and frontend tests

## Prerequisites

Depending on the components being run:

- Java 21 and Maven Wrapper
- Node.js and npm
- PostgreSQL 17 or a compatible development/test database
- Keycloak
- Docker and Docker Compose for the provided local infrastructure

Use the repository-specific scripts and configuration examples when running a component.

## Getting Started

1. Configure PostgreSQL and Keycloak for local development.
2. Configure backend environment variables and frontend Vite variables.
3. Start the backend and frontend development services.
4. Use the frontend environment example and backend application configuration as defaults only; align redirect URIs and Keycloak clients before authentication flows are used.
5. Run repository tests and checks before proposing changes.

Detailed setup commands and API implementation details belong in repository and backend technical documentation, not this general README.

## Environment Configuration

Common variable categories include:

- Database URL, username and password
- Keycloak issuer, realm, base URL and backend client credentials
- JWT expected audiences
- CORS allowed origins
- Refresh-cookie security and SameSite settings
- Keycloak redirect/client settings
- Frontend API base URL
- Frontend Keycloak URL, realm, client ID and redirect URI

Use environment-specific secret stores or ignored local environment files. Never place real passwords, client secrets, tokens or credentials in documentation or source control.

## Development Workflow

- Keep backend and frontend changes in their respective repositories.
- Run targeted tests first, then relevant full suites.
- Keep Flyway migrations immutable once applied.
- Verify authorization and sensitive resources on the server.
- Update documentation when routes, roles or configuration behavior change.
- Preserve unrelated working-tree changes.

## Current Project Status

The application has implemented backend and frontend modules for authentication, workspaces/projects, deliverables, activity, notifications and invoices. Phase 11 security/reliability hardening is **PARTIALLY COMPLETED / BLOCKED**: production/runtime, complete authorization-matrix, PostgreSQL/Flyway and performance evidence may still be incomplete. Current source and test evidence should be checked before making production-readiness claims.

## License

No project-level license file or repository license declaration was found in the audited repositories. License status is **unverified** and a license should not be claimed until project owners provide documentation.
