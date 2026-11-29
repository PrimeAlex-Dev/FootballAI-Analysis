CREATE TABLE registration_rate_limits (
    ip_key CHAR(64) PRIMARY KEY,
    window_started_at TIMESTAMPTZ NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    success_count INTEGER NOT NULL DEFAULT 0 CHECK (success_count >= 0),
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_registration_rate_limits_updated_at ON registration_rate_limits (updated_at);
