# Copilot Project Memory

## Project
- Name: Corporate Travel Reimbursement System
- Runtime baseline: Java 21 LTS
- Framework: Spring Boot 3.x with Gradle Kotlin DSL
- AI stack: Spring AI + Ollama (qwen2.5:7b chat, nomic-embed-text embeddings) + pgvector

## Scope Decisions
- Persistence strategy: JPA for transactional data + JDBC for vector similarity queries.
- Receipt storage: PostgreSQL BYTEA in receipts.content_data (DB_BLOB marker in storage_path).
- Legacy receipt compatibility: if content_data is empty, read existing filesystem path from storage_path.
- Auth policy: JWT access token 1h, refresh token 7d.
- UI framework: Bootstrap 5 + Thymeleaf.
- Delivery model: phased implementation completed through phase 8 and subsequent UX/workflow iterations.

## Current Progress
- Completed phases:
	- Phase 1 data layer: entities, repositories, Flyway core schema, pgvector enablement.
	- Phase 2 security layer: JWT auth, refresh token rotation, RBAC security config.
	- Phase 3 workflow layer: reimbursement submission and manager/finance approvals with audit logs.
	- Phase 4 AI layer: extract, summarize, fraud-check workflows with fallback behavior.
	- Phase 5 UI layer: role-aware Thymeleaf pages and client-side workflow orchestration.
	- Phase 6 containers: Dockerfile, docker-compose stack, Ollama model bootstrap.
	- Phase 7 tests: unit tests and Testcontainers integration for vector repository.
	- Phase 8 runbook: complete README and operation guidance.
- Post-phase updates delivered:
	- Employee dashboard supports edit/delete for allowed statuses.
	- Manager and Finance approval screens use queue APIs and automatic item selection.
	- Receipt upload/list/update/content flows are available with role and ownership controls.
	- Receipt preview modal supports inline image/PDF display.
	- AI fraud check degrades gracefully when embedding model is unavailable.

## Next Planned Phase
- Stabilization and cleanup:
	- Remove obsolete filesystem-only receipt guidance where no longer applicable.
	- Consider migration/backfill script for legacy file receipts into content_data.
	- Continue hardening tests around receipt and queue workflows.
