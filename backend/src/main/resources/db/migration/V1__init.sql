CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    name          VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL
);

CREATE TABLE job_applications (
    id           UUID PRIMARY KEY,
    user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    company      VARCHAR(150) NOT NULL,
    position     VARCHAR(150) NOT NULL,
    url          VARCHAR(500),
    location     VARCHAR(150),
    modality     VARCHAR(20),
    status       VARCHAR(20)  NOT NULL,
    salary_min   INTEGER,
    salary_max   INTEGER,
    applied_at   DATE,
    follow_up_at DATE,
    notes        TEXT,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT salary_range CHECK (salary_min IS NULL OR salary_max IS NULL OR salary_min <= salary_max)
);

CREATE INDEX idx_job_applications_user_status ON job_applications (user_id, status);
CREATE INDEX idx_job_applications_user_follow_up ON job_applications (user_id, follow_up_at);

CREATE TABLE status_changes (
    id             UUID PRIMARY KEY,
    application_id UUID        NOT NULL REFERENCES job_applications (id) ON DELETE CASCADE,
    from_status    VARCHAR(20),
    to_status      VARCHAR(20) NOT NULL,
    note           VARCHAR(500),
    changed_at     TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_status_changes_application ON status_changes (application_id, changed_at);
