-- Phase 0 baseline migration placeholder.
-- Phase 1 will add full normalized schema and pgvector setup.

CREATE TABLE IF NOT EXISTS flyway_phase_marker (
    id BIGSERIAL PRIMARY KEY,
    phase_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO flyway_phase_marker (phase_name)
VALUES ('phase0-baseline');
