-- Identificador de la candidatura en el portal de origen (para sincronizar sin duplicar)
ALTER TABLE job_applications ADD COLUMN external_id VARCHAR(200);

CREATE UNIQUE INDEX uq_job_applications_external
    ON job_applications (user_id, source, external_id)
    WHERE external_id IS NOT NULL;

-- Cuentas conectadas (InfoJobs). Los tokens se guardan cifrados con AES-GCM.
CREATE TABLE integration_connections (
    user_id       UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider      VARCHAR(30) NOT NULL,
    access_token  TEXT        NOT NULL,
    refresh_token TEXT,
    expires_at    TIMESTAMPTZ NOT NULL,
    connected_at  TIMESTAMPTZ NOT NULL,
    last_sync_at  TIMESTAMPTZ,
    PRIMARY KEY (user_id, provider)
);
