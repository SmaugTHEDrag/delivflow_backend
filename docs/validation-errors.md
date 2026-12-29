# Validation and Errors

## Status

**Implemented:** Jakarta validation and `GlobalExceptionHandler` are present.

## Request validation

Controllers use `@Valid` on request DTOs and DTO constraints define field requirements. Validation failures should use the project-defined 400 response shape.

## Global handling

`src/main/java/com/example/delivflowbackend/common/exception/GlobalExceptionHandler.java` handles application exceptions and validation failures. Unexpected exceptions are expected to receive a generic client response while server-side diagnostics are logged safely.

## HTTP status policy

- 400: invalid request or validation
- 401: authentication required/invalid credentials or token
- 403: authenticated but forbidden
- 404: resource not found under the project's exposure policy
- 409: conflict
- 500/503: unexpected or integration/service failure

Exact controller behavior should be verified rather than assumed.

## Sensitive information

Client responses should not expose stack traces, SQL details or internal exception messages. Logs must not include passwords, JWTs, refresh cookies or secrets.
