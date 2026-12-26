-- Seed core reference data idempotently (safe to run on existing databases)

INSERT INTO roles (name, description) VALUES
    ('ROLE_ADMIN', 'Full Campus360 administrator access'),
    ('ROLE_STAFF', 'Staff reviewer with admissions and student management access'),
    ('ROLE_APPLICANT', 'Verified applicant portal access'),
    ('ROLE_STUDENT', 'Active enrolled student dashboard access'),
    ('ROLE_ALUMNI', 'Graduated alumnus dashboard access')
ON CONFLICT (name) DO NOTHING;

INSERT INTO company_aliases (alias, normalized_name) VALUES
    ('tcs', 'tata consultancy services'),
    ('zoho corp', 'zoho corporation'),
    ('l&t', 'larsen and toubro')
ON CONFLICT (alias) DO NOTHING;

INSERT INTO event_checkpoints (consumer_name, last_processed_event_id) VALUES
    ('email_notifier', 0),
    ('report_builder', 0)
ON CONFLICT (consumer_name) DO NOTHING;
