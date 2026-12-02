CREATE TABLE csv_preview (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES studio_user,
    digest VARCHAR(64) NOT NULL,
    versions TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (now() + interval '15 minutes')
);
CREATE INDEX csv_preview_expiry ON csv_preview(expires_at);
