# GitHub Actions Continuous Deployment

## CI to CD flow

The backend CD workflow starts only after the existing **Backend CI** workflow completes successfully.
It requires the successful run to belong to this repository, originate from a push rather than a pull request,
and have `main` as its source branch. CD checks out `github.event.workflow_run.head_sha`, so the image is
built from the exact commit that passed CI.

## GHCR publishing

The backend workflow builds [Dockerfile](../Dockerfile) for `linux/amd64` and publishes it to:

```text
ghcr.io/<lowercase-repository-owner>/delivflow-backend
```

Tags:

- `<commit-sha>` for every published release image.
- `latest` for successful `main` branch runs.

The workflow uses `GITHUB_TOKEN` with read repository and write packages permissions. No image is published
when CI fails. Docker Buildx uses GitHub Actions cache scopes for repeatable rebuilds.

OCI labels record the source repository and exact CI commit SHA. Third-party workflow actions are pinned to
immutable commit SHAs, and Buildx publishes provenance attestations.

The Docker image:

- uses Java 21 for compilation and the Eclipse Temurin Java 21 JRE for runtime;
- performs a Maven Wrapper build inside the image and does not reuse local `target/` output;
- copies only the executable Spring Boot JAR into the runtime stage;
- runs as UID/GID `10001`;
- exposes port `8080`, the default Spring Boot application port;
- does not copy `.git`, `.github`, `target/`, `.env`, Maven cache state, or frontend assets;
- sets container-aware JVM heap sizing with `MaxRAMPercentage=75.0`.

## Required GitHub configuration

No secrets are required for GHCR publication beyond the automatically provided `GITHUB_TOKEN`.

Configure these GitHub Environments for future VPS deployment:

### `staging`

Required when VPS deployment is implemented:

- Secrets: `VPS_HOST`, `VPS_USER`, `VPS_SSH_PRIVATE_KEY`
- Variables: `VPS_DEPLOY_PORT` or an approved deployment transport variable, `VPS_APP_DIRECTORY`
- Repository or environment values for database, Redis, RabbitMQ, Keycloak, Resend, and application configuration

Do not place private keys or production credentials in workflow YAML or documentation.

### `production`

- Require manual approval through GitHub Environment protection rules.
- Add the same VPS and application configuration after a staging review.
- Production must never be deployed by an arbitrary push or branch.

The remote host, SSH configuration, Compose deployment file, reverse proxy, and verification command have not
been confirmed. No SSH deployment is present in the current workflow.

## Deploying a future VPS release

Before enabling VPS deployment:

1. Confirm the production Compose file and service names.
2. Confirm the image service, container name, network, volumes, and exposed host port.
3. Confirm PostgreSQL, Redis, RabbitMQ, Keycloak, and Resend runtime configuration.
4. Add staging/prod secrets and variables to GitHub Environments.
5. Add a deployment step that pulls the commit-SHA image and recreates only the application container.
6. Verify `/actuator/health/liveness`, `/actuator/health/readiness`, and `/api/ping`.

Do not invent remote paths or credentials. Do not run destructive database or Docker volume commands.

## Verification and rollback

Record the deployed commit SHA and verify:

- Container status and logs.
- `/api/ping` returns `OK`.
- Actuator liveness/readiness endpoints are healthy.
- Database Flyway startup succeeds.
- PostgreSQL, Redis, RabbitMQ, and Keycloak connectivity is healthy.

Rollback is an explicit redeploy of the prior known-good commit-SHA image. Do not use Flyway rollback,
automatic migration rollback, database reset, or Docker volume removal as a deployment rollback.

## Health endpoints

The backend exposes the following verified endpoints:

- `/api/ping`: public uptime endpoint that returns `OK`;
- `/actuator/health`: public aggregate Spring Actuator health endpoint;
- `/actuator/health/liveness`: public liveness probe when health probes are enabled;
- `/actuator/health/readiness`: public readiness probe when health probes are enabled.

The security configuration permits health and ping requests without JWT authentication. Future VPS verification
should prefer `/api/ping` plus liveness/readiness probes rather than exposing other Actuator details.

## Required runtime dependencies

A production-like backend container requires reachable infrastructure:

- PostgreSQL with a migrated application schema;
- Keycloak issuer and realm configuration for OAuth2/JWT startup;
- Redis only if the project-template cache is enabled or a specific deployment profile requires it;
- RabbitMQ for asynchronous invitation email behavior;
- Resend credentials and invitation encryption configuration for external email delivery.

PostgreSQL, Redis, RabbitMQ, and Keycloak variables must be supplied through the confirmed VPS deployment
configuration or GitHub Environment secrets/variables. The image itself must not contain these values.
