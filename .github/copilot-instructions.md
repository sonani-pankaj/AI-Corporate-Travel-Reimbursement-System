# Repository Instructions

## Working Model
- Implement in phases and pause for approval between phases.
- Keep architecture layered: controllers -> services -> repositories.
- Use DTOs for API boundaries; avoid exposing entities directly.
- Preserve role-specific workflows and ownership checks when modifying reimbursement or receipt features.

## Technical Standards
- Java 21 language level.
- Spring Boot 3.x and Gradle Kotlin DSL.
- Flyway migrations must be additive and idempotent where possible.
- AI prompts reside in src/main/resources/ai/prompts.
- Receipt binary content is stored in PostgreSQL receipts.content_data (BYTEA).
- Keep legacy filesystem fallback read support in place unless a full data backfill is completed.
- Frontend remains Thymeleaf + static/js/app.js with role-aware guards.

## Security Baseline
- JWT-based authentication and role-based authorization.
- Roles: EMPLOYEE, MANAGER, FINANCE_ADMIN, SYSTEM_ADMIN.
- Protect write operations; validate ownership constraints.
- Employee can edit/delete only own reimbursements in allowed statuses.
- Manager and Finance decisions should use queue-based assignment, not manual free-form IDs.

## Testing Baseline
- Unit tests for service logic.
- Integration tests with Testcontainers PostgreSQL.
- Add dedicated tests for AI endpoints and fallback behavior.
- Add or update tests whenever changing receipt storage/access rules or approval queue flows.
