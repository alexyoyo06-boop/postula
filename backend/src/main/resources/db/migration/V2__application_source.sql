-- Portal de empleo del que viene la candidatura (InfoJobs, LinkedIn, Indeed, web de la empresa...)
ALTER TABLE job_applications ADD COLUMN source VARCHAR(50);

CREATE INDEX idx_job_applications_user_source ON job_applications (user_id, source);
