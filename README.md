# Corporate Travel Reimbursement System

Production-ready baseline for a corporate reimbursement platform with AI-assisted receipt extraction, summaries, and fraud checks.

## Stack

- Java 21
- Spring Boot 3.x
- Gradle Kotlin DSL
- Spring Security (JWT)
- Spring Data JPA + JDBC (hybrid for pgvector queries)
- PostgreSQL + pgvector extension
- Flyway migrations
- Spring AI + Ollama
- Thymeleaf + Bootstrap UI
- Docker + Docker Compose
- JUnit + Mockito + Testcontainers

## Architecture

```text
+--------------------------------------------------------------------------------+
|                                Web / API Clients                               |
|  Browser (Thymeleaf UI), REST clients (curl/Postman), mobile capture uploads   |
+-------------------------------------------+------------------------------------+
                                            |
                                            v
+--------------------------------------------------------------------------------+
|                         Spring Boot Application (Port 8080)                    |
|                                                                                |
|  Controllers                                                                   |
|  - AuthController          - ReimbursementController        - AiController      |
|  - WebPageController       - HealthController                                      |
|                                                                                |
|  Services                                                                      |
|  - AuthService             - ReimbursementService           - CurrentUserService |
|  - AiWorkflowService       - PromptTemplateService                              |
|                                                                                |
|  Security                                                                      |
|  - SecurityConfig           - JwtAuthenticationFilter       - JwtTokenProvider  |
|  - AppUserDetailsService                                                   |
|                                                                                |
|  Persistence                                                                  |
|  - JPA Repositories (users, reimbursements, receipts, approvals, audit, etc.) |
|  - JDBC Repository for pgvector nearest-neighbor similarity                    |
|                                                                                |
|  Flyway Migrations                                                             |
|  - Core schema, pgvector enablement, refresh-token schema                      |
+-------------------------------------------+------------------------------------+
                                            |
                    +-----------------------+-----------------------+
                    |                                               |
                    v                                               v
+------------------------------------+              +--------------------------------+
| PostgreSQL + pgvector              |              | Ollama                         |
| - transactional tables             |              | - chat model (qwen2.5:7b)     |
| - embedding_records (vector)       |              | - embedding model              |
| - similarity search (<=>)          |              |   (nomic-embed-text)           |
+------------------------------------+              +--------------------------------+
```

## Project Structure

```text
src/main/java/net/aigrama/travel/reimburse
  config/
  controllers/
  services/
  repositories/
  entities/
  dto/
  ai/
    prompts/
    services/
  security/
  utils/

src/main/resources
  templates/
  static/
  db/migration/
  ai/prompts/
```

## Prerequisites

### Local Run

- JDK 21
- Docker Desktop (recommended even for local DB/Ollama)
- Optional: local Gradle (wrapper is included)

### Full Container Run

- Docker Desktop with Compose v2+

## Configuration

Key properties are in [src/main/resources/application.yml](src/main/resources/application.yml).

Environment variables you can override:

- `DB_URL`
- `DB_USER`
- `DB_PASSWORD`
- `OLLAMA_BASE_URL`
- `OLLAMA_CHAT_MODEL`
- `OLLAMA_EMBEDDING_MODEL`
- `JWT_SECRET`
- `RECEIPT_STORAGE_DIR`

Reference values are provided in [.env.example](.env.example).

## Runbook

### Option 1: Full Docker Compose (recommended)

1. Copy env template if needed:

```powershell
Copy-Item .env.example .env
```

2. Start platform:

```powershell
docker compose up --build
```

3. Verify health:

```powershell
curl http://localhost:8080/api/health
```

4. Stop platform:

```powershell
docker compose down
```

Notes:
- Compose includes an `ollama-init` sidecar that pulls required models before app startup.
- Containers and startup sequencing are defined in [docker-compose.yml](docker-compose.yml).

### Option 2: Hybrid Local (App local, services in Docker)

1. Start only DB + Ollama:

```powershell
docker compose up postgres ollama ollama-init
```

2. Run app locally:

```powershell
.\gradlew.bat bootRun
```

## Database Migrations

Flyway runs automatically on startup.

Migration files:
- [src/main/resources/db/migration/V1__baseline.sql](src/main/resources/db/migration/V1__baseline.sql)
- [src/main/resources/db/migration/V2__enable_pgvector.sql](src/main/resources/db/migration/V2__enable_pgvector.sql)
- [src/main/resources/db/migration/V3__core_schema.sql](src/main/resources/db/migration/V3__core_schema.sql)
- [src/main/resources/db/migration/V4__refresh_tokens.sql](src/main/resources/db/migration/V4__refresh_tokens.sql)

## API Quickstart

### 1. Register

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "firstName":"Jane",
    "lastName":"Doe",
    "department":"Engineering",
    "email":"jane@corp.test",
    "password":"Password123"
  }'
```

### 2. Login

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@corp.test","password":"Password123"}'
```

Use `accessToken` as `Bearer <token>`.

### 3. Create Reimbursement

```bash
curl -X POST http://localhost:8080/api/reimbursements \
  -H "Authorization: Bearer <ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "title":"Seattle Customer Visit",
    "purpose":"Travel for customer architecture workshop",
    "tripStartDate":"2026-05-10",
    "tripEndDate":"2026-05-12",
    "currency":"USD",
    "totalAmount":842.50
  }'
```

### 4. Get Reimbursement

```bash
curl -X GET http://localhost:8080/api/reimbursements/1 \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

### 5. Manager Approve/Reject

```bash
curl -X POST http://localhost:8080/api/reimbursements/1/approve \
  -H "Authorization: Bearer <MANAGER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"decision":"APPROVED","comments":"Looks good"}'
```

### 6. AI Extract

```bash
curl -X POST http://localhost:8080/api/ai/extract \
  -H "Authorization: Bearer <MANAGER_OR_FINANCE_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"receiptText":"Vendor: Contoso Taxi, Date: 2026-05-10, Total: $42.10"}'
```

### 7. AI Summarize

```bash
curl -X POST http://localhost:8080/api/ai/summarize \
  -H "Authorization: Bearer <MANAGER_OR_FINANCE_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"reimbursementDetails":"3 receipts, total 842.50, customer workshop"}'
```

### 8. AI Fraud Check

```bash
curl -X POST http://localhost:8080/api/ai/fraud-check \
  -H "Authorization: Bearer <FINANCE_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "entityType":"REIMBURSEMENT",
    "entityId":1,
    "contentText":"Taxi 42.10, Hotel 700.00, Meals 100.40",
    "topK":5
  }'
```

## Prompt Templates

- [src/main/resources/ai/prompts/receipt_extraction_prompt.txt](src/main/resources/ai/prompts/receipt_extraction_prompt.txt)
- [src/main/resources/ai/prompts/summary_prompt.txt](src/main/resources/ai/prompts/summary_prompt.txt)
- [src/main/resources/ai/prompts/fraud_detection_prompt.txt](src/main/resources/ai/prompts/fraud_detection_prompt.txt)

## UI Pages

- `/login`
- `/register`
- `/employee/dashboard`
- `/employee/submit`
- `/employee/upload`
- `/manager/review`
- `/finance/dashboard`
- `/ai/summary-panel`

Templates are under [src/main/resources/templates](src/main/resources/templates).

## Security Model

Roles:
- `EMPLOYEE`
- `MANAGER`
- `FINANCE_ADMIN`
- `SYSTEM_ADMIN`

JWT flow:
- Access token (`1h`)
- Refresh token (`7d`) with rotation and server-side hashed storage

## Testing

### Run Tests

```powershell
.\gradlew.bat clean test
```

### Current test coverage highlights

- Auth service unit tests
- AI fallback behavior tests
- pgvector integration test using Testcontainers

Note: The pgvector integration test auto-skips if Docker runtime is unavailable.

## Operational Notes

- Health endpoint: `GET /api/health`
- Receipt storage volume path in container: `/app/uploads/receipts`
- Compose model bootstrap script: [scripts/ollama-init.sh](scripts/ollama-init.sh)
- CI workflow: [.github/workflows/ci.yml](.github/workflows/ci.yml)

## Known Gaps / Next Iterations

- Receipt upload API endpoint is still a placeholder in the UI script.
- Frontend currently uses direct `fetch` calls with token in local storage for MVP velocity.
- CSV export action is scaffolded in UI but backend export endpoint is pending.

## Useful Commands

```powershell
# Build
.\gradlew.bat clean build

# Run tests
.\gradlew.bat clean test

# Start full stack
docker compose up --build

# Validate compose
docker compose config
```
