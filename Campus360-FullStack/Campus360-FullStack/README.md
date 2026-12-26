# Campus360 — Full-Stack Student Lifecycle Platform

Campus360 transforms the existing React (Vite) frontend into a production-ready full-stack application powered by a layered **Spring Boot 3.4 (Java 21)** backend, **PostgreSQL (Supabase)**, **JWT RBAC security**, **Brevo transactional email notifications**, **secure document storage with inline PDF / image / DOCX preview**, and an **append-only domain event log with idempotent replay**.

## Project Structure

```
.
├── frontend/               # Preserved React 19 + Vite UI integrated with Spring Boot REST APIs
├── backend/                # Layered Spring Boot 3.4 REST API (com.campus360.*)
│   ├── src/main/java/com/campus360/
│   │   ├── config/         # Security, CORS, OpenAPI/Swagger, BootstrapDataInitializer
│   │   ├── controller/     # Thin REST controllers
│   │   ├── service/        # Domain service interfaces
│   │   │   └── impl/       # @Transactional service implementations
│   │   ├── repository/     # Spring Data JPA repositories & custom queries
│   │   ├── entity/         # JPA entities (BaseEntity, 1:1, 1:N, M:1, M:N)
│   │   ├── dto/            # Request/response DTOs
│   │   ├── mapper/         # Reusable Entity ↔ DTO mappers
│   │   ├── exception/      # Centralized @RestControllerAdvice handler
│   │   ├── security/       # JWT provider, auth filter, RBAC, scoped staff/portal tokens
│   │   ├── validation/     # Reusable validation & magic-byte checks
│   │   └── util/           # MaaIdGenerator, CompanyNormalizer, ZoneResolver, DocxPreviewConverter
│   └── src/main/resources/
│       ├── application.yml
│       └── db/migration/   # Idempotent Flyway PostgreSQL migrations (V1, V2)
├── docs/ARCHITECTURE.md    # ER diagram, entity relationships & API mapping
└── .env.example            # Environment variable template (no hardcoded secrets)
```

## Quick Start

### 1. Configure Environment Variables

Copy `.env.example` to `.env` (never commit `.env`):

```bash
cp .env.example .env
```

Set at minimum:
- `DB_HOST=db.tfopbbfbqkywqrkqhbjk.supabase.co`
- `DB_PORT=5432`
- `DB_NAME=Campus360`
- `DB_USER=postgres`
- `DB_PASSWORD=<your-supabase-password>`
- `JWT_SECRET=<base64-encoded 64-byte secret>` (`openssl rand -base64 64`)
- `BOOTSTRAP_ADMIN_PASSWORD=<initial-admin-password>` (creates `admin@maatram.org` if not already present)
- `EMAIL_ENABLED`, `EMAIL_PROVIDER`, `EMAIL_FROM_ADDRESS`, `EMAIL_FROM_NAME`, `EMAIL_REPLY_TO`, `BREVO_API_KEY` (Brevo transactional email delivery for OTP, confirmation, and status updates)

> **Note:** Flyway migrations (`V1__init_schema.sql`, `V2__seed_reference_data.sql`) use `CREATE TABLE IF NOT EXISTS` / `ON CONFLICT DO NOTHING` and `baseline-on-migrate: true` so existing database data is preserved.

### 2. Run the Spring Boot Backend

```bash
cd backend
export $(grep -v '^#' ../.env | xargs)
mvn spring-boot:run
```

- API base URL: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Health check: `http://localhost:8080/actuator/health`

### 3. Run the React Frontend

```bash
cd frontend
cp .env.example .env   # VITE_USE_MOCK=false, VITE_API_URL=http://localhost:8080
npm install
npm run dev
```

Frontend runs at `http://localhost:5173`.

## Running Tests

### Backend (Unit + Full Integration Tests)

```bash
cd backend
mvn test
```

Runs against H2 in PostgreSQL compatibility mode (`test` profile) covering:
- `MaaIdGenerator`, `ApplicationTransitions`, `ZoneResolver`, `DocxPreviewConverter` (XXE/XSS safety)
- Staff BCrypt login & JWT issuance
- Portal OTP verification & scoped JWT access isolation
- Real application submission & unique reference generation
- Multipart PDF upload & secure inline preview (`Content-Disposition: inline`)
- Idempotent domain event replay (zero duplicate processing)

### Frontend Production Build

```bash
cd frontend
npm run build
```

## Key Features Implemented

- **Preserved React Frontend**: Original UI, styling, navigation, and pages intact; mock mode still toggleable via `VITE_USE_MOCK`.
- **Role-Based JWT Security**: Separate `STAFF` and `PORTAL` JWT scopes with BCrypt password hashing and CORS configuration.
- **Brevo Transactional Email Notifications**: Brevo REST API (`POST /v3/smtp/email`) HTML + plain-text emails for OTP login, application confirmation, and status updates, backed by `email_notification_logs` (`UNIQUE(idempotency_key)`) to prevent duplicates and isolate delivery errors.
- **Secure Document Management & Inline Preview**: Multipart upload with extension, MIME, size, and magic-byte validation; UUID-named storage with path-traversal protection and SHA-256 checksum; inline preview modal for **PDF**, **images**, **DOCX** (server-side XXE-hardened HTML conversion), and **TXT/CSV**.
- **ER-Driven PostgreSQL Schema**: `1:1`, `1:N`, `M:1`, and `M:N` (`user_roles`) relationships with indexes, unique constraints, and Flyway migrations.
- **Scheduled Batch Completion**: Daily `@Scheduled` job moves students reaching graduation year from `ACTIVE` to `GRADUATED` and provisions their linked alumni profile once.
