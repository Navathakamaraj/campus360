-- Campus360 PostgreSQL Schema Migration (Idempotent - safe against existing databases)
-- Compatible with Supabase PostgreSQL 15+

CREATE TABLE IF NOT EXISTS roles (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(40) NOT NULL UNIQUE,
    description VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS persons (
    id BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(80) NOT NULL,
    last_name VARCHAR(80) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    phone VARCHAR(20),
    date_of_birth DATE,
    gender VARCHAR(20),
    profile_photo_data TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_persons_email ON persons (LOWER(email));
CREATE INDEX IF NOT EXISTS idx_persons_phone ON persons (phone);
CREATE INDEX IF NOT EXISTS idx_persons_name ON persons (LOWER(first_name), LOWER(last_name));

CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    person_id BIGINT UNIQUE REFERENCES persons(id) ON DELETE SET NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    user_type VARCHAR(30) NOT NULL DEFAULT 'ADMIN',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_users_email ON users (LOWER(email));

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE IF NOT EXISTS admission_cycles (
    id BIGSERIAL PRIMARY KEY,
    cycle_name VARCHAR(120) NOT NULL,
    academic_year VARCHAR(20) NOT NULL UNIQUE,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UPCOMING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_cycle_dates CHECK (end_date > start_date)
);
CREATE INDEX IF NOT EXISTS idx_cycles_status ON admission_cycles (status);

CREATE TABLE IF NOT EXISTS applications (
    id BIGSERIAL PRIMARY KEY,
    person_id BIGINT NOT NULL REFERENCES persons(id) ON DELETE RESTRICT,
    cycle_id BIGINT NOT NULL REFERENCES admission_cycles(id) ON DELETE RESTRICT,
    application_number VARCHAR(40) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    status_reason VARCHAR(500),
    district VARCHAR(60),
    preferred_course VARCHAR(80),
    application_data JSONB NOT NULL DEFAULT '{}'::jsonb,
    submitted_at TIMESTAMPTZ,
    reviewed_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    resume_token VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_applications_person_cycle UNIQUE (person_id, cycle_id)
);
CREATE INDEX IF NOT EXISTS idx_applications_cycle_status ON applications (cycle_id, status);
CREATE INDEX IF NOT EXISTS idx_applications_district ON applications (district);
CREATE INDEX IF NOT EXISTS idx_applications_number ON applications (application_number);
CREATE INDEX IF NOT EXISTS idx_applications_person ON applications (person_id);

CREATE TABLE IF NOT EXISTS documents (
    id BIGSERIAL PRIMARY KEY,
    person_id BIGINT REFERENCES persons(id) ON DELETE SET NULL,
    application_id BIGINT REFERENCES applications(id) ON DELETE CASCADE,
    doc_type VARCHAR(50),
    label VARCHAR(120),
    file_name VARCHAR(200) NOT NULL,
    content_type VARCHAR(150) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_key VARCHAR(500) NOT NULL UNIQUE,
    sha256_checksum VARCHAR(64),
    upload_status VARCHAR(30) NOT NULL DEFAULT 'UPLOADED',
    review_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW',
    review_reason VARCHAR(300),
    reviewed_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMPTZ,
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_document_size CHECK (file_size > 0)
);
CREATE INDEX IF NOT EXISTS idx_documents_application ON documents (application_id);
CREATE INDEX IF NOT EXISTS idx_documents_person ON documents (person_id);
CREATE INDEX IF NOT EXISTS idx_documents_upload_status ON documents (upload_status);

CREATE TABLE IF NOT EXISTS students (
    id BIGSERIAL PRIMARY KEY,
    person_id BIGINT NOT NULL UNIQUE REFERENCES persons(id) ON DELETE RESTRICT,
    application_id BIGINT UNIQUE REFERENCES applications(id) ON DELETE SET NULL,
    maa_id VARCHAR(30) NOT NULL UNIQUE,
    admission_date DATE NOT NULL,
    department VARCHAR(80) NOT NULL,
    enrollment_status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    graduation_year INTEGER,
    volunteering_details TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_students_status ON students (enrollment_status);
CREATE INDEX IF NOT EXISTS idx_students_department ON students (department);
CREATE INDEX IF NOT EXISTS idx_students_maa_id ON students (maa_id);

CREATE TABLE IF NOT EXISTS college_events (
    id BIGSERIAL PRIMARY KEY,
    event_name VARCHAR(160) NOT NULL,
    description TEXT,
    event_date DATE NOT NULL,
    location VARCHAR(160),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_college_events_date ON college_events (event_date DESC);

CREATE TABLE IF NOT EXISTS event_attendance (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL REFERENCES college_events(id) ON DELETE CASCADE,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    attendance_status VARCHAR(20) NOT NULL,
    mark_method VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    marked_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    marked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_event_attendance_event_student UNIQUE (event_id, student_id)
);
CREATE INDEX IF NOT EXISTS idx_attendance_event ON event_attendance (event_id);
CREATE INDEX IF NOT EXISTS idx_attendance_student ON event_attendance (student_id);

CREATE TABLE IF NOT EXISTS volunteer_opportunities (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(500) NOT NULL,
    event_date DATE NOT NULL,
    location VARCHAR(120) NOT NULL,
    volunteers_needed INTEGER NOT NULL,
    eligible_department VARCHAR(80),
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_vol_needed CHECK (volunteers_needed >= 1)
);
CREATE INDEX IF NOT EXISTS idx_vol_opp_status_date ON volunteer_opportunities (status, event_date);

CREATE TABLE IF NOT EXISTS volunteer_participations (
    id BIGSERIAL PRIMARY KEY,
    opportunity_id BIGINT NOT NULL REFERENCES volunteer_opportunities(id) ON DELETE CASCADE,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'REGISTERED',
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_vol_part_opp_student UNIQUE (opportunity_id, student_id)
);

CREATE TABLE IF NOT EXISTS volunteer_activities (
    id BIGSERIAL PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    activity_name VARCHAR(150) NOT NULL,
    event_date DATE NOT NULL,
    details VARCHAR(500) NOT NULL,
    document_id BIGINT UNIQUE REFERENCES documents(id) ON DELETE SET NULL,
    document_metadata JSONB,
    review_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW',
    review_reason VARCHAR(300),
    reviewed_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_vol_act_student ON volunteer_activities (student_id);
CREATE INDEX IF NOT EXISTS idx_vol_act_status ON volunteer_activities (review_status);

CREATE TABLE IF NOT EXISTS companies (
    id BIGSERIAL PRIMARY KEY,
    company_name VARCHAR(160) NOT NULL,
    normalized_name VARCHAR(160) NOT NULL,
    industry VARCHAR(100),
    website VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_companies_normalized ON companies (normalized_name);

CREATE TABLE IF NOT EXISTS company_aliases (
    id BIGSERIAL PRIMARY KEY,
    alias VARCHAR(120) NOT NULL UNIQUE,
    normalized_name VARCHAR(160) NOT NULL,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS alumni_registrations (
    id BIGSERIAL PRIMARY KEY,
    person_id BIGINT NOT NULL REFERENCES persons(id) ON DELETE RESTRICT,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE RESTRICT,
    graduation_year INTEGER NOT NULL,
    department VARCHAR(80) NOT NULL,
    current_company VARCHAR(160),
    current_job_title VARCHAR(160),
    registration_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    review_reason VARCHAR(300),
    verified_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    verified_at TIMESTAMPTZ,
    registered_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_alumni_reg_status ON alumni_registrations (registration_status);

CREATE TABLE IF NOT EXISTS alumni (
    id BIGSERIAL PRIMARY KEY,
    person_id BIGINT NOT NULL UNIQUE REFERENCES persons(id) ON DELETE RESTRICT,
    student_id BIGINT NOT NULL UNIQUE REFERENCES students(id) ON DELETE RESTRICT,
    registration_id BIGINT UNIQUE REFERENCES alumni_registrations(id) ON DELETE SET NULL,
    graduation_year INTEGER NOT NULL,
    department VARCHAR(80) NOT NULL,
    alumni_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    career_status VARCHAR(30) DEFAULT 'SEEKING_EMPLOYMENT',
    company_name VARCHAR(160),
    job_title VARCHAR(160),
    institution_name VARCHAR(160),
    study_program VARCHAR(160),
    government_department VARCHAR(160),
    other_details VARCHAR(300),
    career_updated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_alumni_grad_year ON alumni (graduation_year);
CREATE INDEX IF NOT EXISTS idx_alumni_career_status ON alumni (career_status);

CREATE TABLE IF NOT EXISTS career_history (
    id BIGSERIAL PRIMARY KEY,
    alumni_id BIGINT NOT NULL REFERENCES alumni(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    job_title VARCHAR(160) NOT NULL,
    employment_type VARCHAR(30) NOT NULL DEFAULT 'FULL_TIME',
    start_date DATE NOT NULL,
    end_date DATE,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    source VARCHAR(30) NOT NULL DEFAULT 'SELF_REPORTED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_career_alumni ON career_history (alumni_id);
CREATE INDEX IF NOT EXISTS idx_career_company_current ON career_history (company_id, is_current);

CREATE TABLE IF NOT EXISTS domain_events (
    id BIGSERIAL PRIMARY KEY,
    event_uuid VARCHAR(36) NOT NULL UNIQUE,
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    event_data JSONB NOT NULL DEFAULT '{}'::jsonb,
    event_version INTEGER NOT NULL DEFAULT 1,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_domain_events_agg ON domain_events (aggregate_type, aggregate_id);
CREATE INDEX IF NOT EXISTS idx_domain_events_type ON domain_events (event_type);
CREATE INDEX IF NOT EXISTS idx_domain_events_occurred ON domain_events (occurred_at DESC);

CREATE TABLE IF NOT EXISTS event_checkpoints (
    id BIGSERIAL PRIMARY KEY,
    consumer_name VARCHAR(80) NOT NULL UNIQUE,
    last_processed_event_id BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS processed_events (
    id BIGSERIAL PRIMARY KEY,
    consumer_name VARCHAR(80) NOT NULL,
    event_uuid VARCHAR(36) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_processed_events_consumer_uuid UNIQUE (consumer_name, event_uuid)
);
CREATE INDEX IF NOT EXISTS idx_processed_events_consumer ON processed_events (consumer_name);

CREATE TABLE IF NOT EXISTS email_otps (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(160) NOT NULL,
    otp_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_email_otps_lookup ON email_otps (LOWER(email), expires_at);

CREATE TABLE IF NOT EXISTS email_notification_logs (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(180) NOT NULL UNIQUE,
    recipient_email VARCHAR(160) NOT NULL,
    notification_type VARCHAR(60) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT,
    aggregate_type VARCHAR(50),
    aggregate_id BIGINT,
    sent_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_email_logs_recipient ON email_notification_logs (LOWER(recipient_email));
CREATE INDEX IF NOT EXISTS idx_email_logs_status ON email_notification_logs (status);
