# Campus360 — System Architecture & ER Diagram

## 1. Overview

Campus360 is a full-stack Student Lifecycle Platform built by preserving the existing React (Vite) frontend (`frontend/`) and powering it with a layered, object-oriented Spring Boot 3 (Java 21) REST backend (`backend/`) connected to PostgreSQL (Supabase).

## 2. Backend Layered Architecture

```
com.campus360
├── config/          # Security, CORS, OpenAPI/Swagger, Storage, Scheduling, Async, Jackson
├── controller/      # REST API controllers (thin, validated, delegated to services)
├── service/         # Domain service interfaces (abstraction & polymorphism)
│   └── impl/        # Concrete @Service implementations with @Transactional boundaries
├── repository/      # Spring Data JPA repositories & custom queries
├── entity/          # JPA entities, BaseEntity inheritance, relationships & constraints
├── dto/             # Request/Response DTOs cleanly separated from JPA entities
├── mapper/          # Reusable Entity <-> DTO mappers
├── exception/       # Custom exceptions + @RestControllerAdvice global handler
├── security/        # JWT provider, auth filter, RBAC, separate Staff & Portal JWT scopes
├── validation/      # Reusable validators (phone, Maa ID, safe text, file extension/MIME/magic bytes)
└── util/            # CompanyNormalizer, MaaIdGenerator, ZoneResolver, DocxPreviewConverter
```

## 3. Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    PERSONS ||--o| USERS : "has account (1:1)"
    USERS }o--o{ ROLES : "assigned via user_roles (M:N)"
    PERSONS ||--o{ APPLICATIONS : "submits (1:N)"
    ADMISSION_CYCLES ||--o{ APPLICATIONS : "contains (1:N)"
    USERS ||--o{ APPLICATIONS : "reviews (1:N)"
    PERSONS ||--o| STUDENTS : "enrolls as (1:1)"
    APPLICATIONS ||--o| STUDENTS : "results in (1:1)"
    PERSONS ||--o{ DOCUMENTS : "owns (1:N)"
    APPLICATIONS ||--o{ DOCUMENTS : "attaches (1:N)"
    USERS ||--o{ DOCUMENTS : "reviews (1:N)"
    COLLEGE_EVENTS ||--o{ EVENT_ATTENDANCE : "records (1:N)"
    STUDENTS ||--o{ EVENT_ATTENDANCE : "attends (1:N)"
    USERS ||--o{ EVENT_ATTENDANCE : "marks (1:N)"
    VOLUNTEER_OPPORTUNITIES ||--o{ VOLUNTEER_PARTICIPATIONS : "has (1:N)"
    STUDENTS ||--o{ VOLUNTEER_PARTICIPATIONS : "joins (1:N)"
    STUDENTS ||--o{ VOLUNTEER_ACTIVITIES : "logs (1:N)"
    DOCUMENTS ||--o| VOLUNTEER_ACTIVITIES : "evidences (1:1)"
    USERS ||--o{ VOLUNTEER_ACTIVITIES : "reviews (1:N)"
    PERSONS ||--o{ ALUMNI_REGISTRATIONS : "requests (1:N)"
    STUDENTS ||--o{ ALUMNI_REGISTRATIONS : "linked to (1:N)"
    USERS ||--o{ ALUMNI_REGISTRATIONS : "verifies (1:N)"
    PERSONS ||--o| ALUMNI : "becomes (1:1)"
    STUDENTS ||--o| ALUMNI : "graduates to (1:1)"
    ALUMNI_REGISTRATIONS ||--o| ALUMNI : "approved into (1:1)"
    ALUMNI ||--o{ CAREER_HISTORY : "has jobs (1:N)"
    COMPANIES ||--o{ CAREER_HISTORY : "employs via (1:N)"
    COMPANIES ||--o{ COMPANY_ALIASES : "aliases (1:N)"
    DOMAIN_EVENTS ||--o{ PROCESSED_EVENTS : "deduped by event_uuid"
    EVENT_CHECKPOINTS ||--o{ PROCESSED_EVENTS : "tracks consumer"
```

## 4. Entity Relationships Explained

| Relationship | Cardinality | JPA Mapping | Notes |
|---|---|---|---|
| `User` ↔ `Role` | Many-to-Many | `@ManyToMany` + `@JoinTable("user_roles")` | Role-based access control (`ROLE_ADMIN`, `ROLE_STAFF`, `ROLE_APPLICANT`, `ROLE_STUDENT`, `ROLE_ALUMNI`). |
| `User` ↔ `Person` | One-to-One | `@OneToOne` + `@JoinColumn("person_id", unique=true)` | Links a login account to its single lifelong person record. |
| `Person` ↔ `Application` | One-to-Many | `@ManyToOne` on `Application.person` | A person may apply across multiple yearly cycles; unique `(person_id, cycle_id)` enforced per active submission. |
| `AdmissionCycle` ↔ `Application` | One-to-Many | `@ManyToOne` on `Application.cycle` | Groups applications by academic year; only one cycle can be `OPEN` at a time. |
| `Application` ↔ `User` | Many-to-One | `@ManyToOne` on `Application.reviewedBy` | Tracks staff member who reviewed/transitioned the application. |
| `Person` ↔ `Student` | One-to-One | `@OneToOne` + `unique(person_id)` | Selecting an applicant creates exactly one `students` row with a persistent `maa_id`. |
| `Application` ↔ `Student` | One-to-One | `@OneToOne` + `unique(application_id)` (nullable) | Nullable for legacy/imported cohorts; links enrolled student to originating application. |
| `Application` ↔ `Document` | One-to-Many | `@ManyToOne` on `Document.application` | Required admission documents (`aadhaar`, `income_certificate`, `marksheet_10`, `marksheet_12`, `student_photo`). |
| `Person` ↔ `Document` | One-to-Many | `@ManyToOne` on `Document.person` | Owning person for secure document access control. |
| `CollegeEvent` ↔ `EventAttendance` | One-to-Many | `@ManyToOne` on `EventAttendance.event` | Attendance sheet per campus event. |
| `Student` ↔ `EventAttendance` | One-to-Many | `@ManyToOne` on `EventAttendance.student` | Unique `(event_id, student_id)` prevents duplicate QR/manual attendance marks. |
| `VolunteerOpportunity` ↔ `VolunteerParticipation` | One-to-Many | `@ManyToOne` on `VolunteerParticipation.opportunity` | Capacity enforced transactionally; unique `(opportunity_id, student_id)`. |
| `Student` ↔ `VolunteerActivity` | One-to-Many | `@ManyToOne` on `VolunteerActivity.student` | Self-submitted volunteering activities verified by admins for rankings. |
| `VolunteerActivity` ↔ `Document` | One-to-One | `@OneToOne` on `VolunteerActivity.document` (nullable) | Optional supporting PDF/JPG/PNG evidence stored securely. |
| `Student` ↔ `AlumniRegistration` | One-to-Many | `@ManyToOne` on `AlumniRegistration.student` | Alumni approval requests referencing an existing student. |
| `Student` ↔ `Alumni` | One-to-One | `@OneToOne` + `unique(student_id)` | Guarantees each student becomes an alumnus at most once. |
| `Alumni` ↔ `CareerHistory` | One-to-Many | `@ManyToOne` on `CareerHistory.alumni` | Complete job history with source (`SELF_REPORTED`, `REFERRAL`, `PLACEMENT`). |
| `Company` ↔ `CareerHistory` | One-to-Many | `@ManyToOne` on `CareerHistory.company` | Normalized company names (`CompanyNormalizer`) allow merging duplicate spellings. |
| `Company` ↔ `CompanyAlias` | One-to-Many | `@ManyToOne` on `CompanyAlias.company` | Database-backed aliases (`tcs` → `tata consultancy services`). |
| `DomainEvent`, `EventCheckpoint`, `ProcessedEvent` | Audit / Outbox | `UNIQUE(consumer_name, event_uuid)` | Append-only event log with idempotent consumer replay and lookback window. |
| `EmailOtp` | Standalone | Indexed on `(email, expires_at)` | Stores BCrypt-hashed 6-digit OTPs with expiry, attempt cap, and rate-limit support. |
| `EmailNotificationLog` | Standalone | `UNIQUE(idempotency_key)` | Guarantees confirmation and status emails are never sent twice. |

## 5. Frontend Module → Backend API Mapping

| Frontend Module | Endpoints |
|---|---|
| Auth / Login | `POST /auth/login`, `POST /auth/logout`, `GET /auth/me` |
| Applicant / Student / Alumni Portal Auth | `POST /public/applicant/request-otp`, `POST /public/applicant/verify-otp` |
| Applicant Portal & Submission | `POST /public/applicant/lookup`, `POST /public/applications`, `POST /public/applications/documents` (multipart) |
| Student Dashboard & Volunteering | `POST /public/student/profile`, `POST /public/student/volunteering`, `POST /public/student/volunteering/opportunities`, `POST /public/student/volunteering/opportunities/join`, `POST /public/student/volunteering/activities`, `POST /public/student/volunteering/activities/list`, `POST /public/student/volunteering/activities/document` |
| Alumni Self-Service | `POST /public/alumni/career-status` |
| Dashboard | `GET /admin/dashboard` |
| Admission Cycles | `GET /admin/cycles`, `POST /admin/cycles`, `PATCH /admin/cycles/{id}`, `GET /admin/cycles/compare` |
| Applications & Bulk/CSV | `GET /admin/applications`, `GET /admin/applications/ids`, `GET /admin/applications/{id}`, `POST /admin/applications/bulk-status`, `POST /admin/applications/import-status`, `GET /admin/applications/rejected`, `POST /admin/applications/{id}/documents/{documentId}/review` |
| Students | `GET /admin/students`, `GET /admin/students/by-maa-id`, `POST /admin/students/graduate` |
| Persons & Timeline | `GET /admin/persons`, `GET /admin/persons/{id}/timeline` |
| College Events & QR Attendance | `GET /admin/college-events`, `POST /admin/college-events`, `GET /admin/college-events/{id}/attendance`, `POST /admin/college-events/{id}/attendance`, `POST /admin/college-events/{id}/attendance/qr` |
| Volunteering Admin | `GET /admin/volunteering`, `POST /admin/volunteering/opportunities`, `POST /admin/volunteering/activities/{id}/review` |
| Alumni & Registrations | `GET /admin/alumni-registrations`, `POST /admin/alumni-registrations/{id}/review`, `GET /admin/alumni`, `GET /admin/alumni/{id}`, `GET /admin/alumni/candidates`, `POST /admin/alumni`, `POST /admin/alumni/{id}/careers` |
| Companies | `GET /admin/companies`, `POST /admin/companies/merge`, `GET /admin/companies/normalize` |
| Documents & Inline Preview | `GET /admin/documents`, `POST /uploads/presign`, `POST /documents/upload`, `GET /documents/{id}/preview`, `GET /documents/{id}/preview-html`, `GET /documents/{id}/download`, `DELETE /documents/{id}` |
| Domain Events & Replay | `GET /admin/events`, `POST /admin/events`, `GET /admin/events/consumers`, `POST /admin/events/replay`, `POST /admin/dev/late-commit` |
| Metadata | `GET /admin/meta`, `GET /public/meta` |
