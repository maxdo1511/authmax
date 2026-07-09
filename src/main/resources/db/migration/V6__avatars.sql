-- V6: profile avatars (global per-user icon + per-tenant feature flag)

ALTER TABLE users
    ADD COLUMN avatar_key           TEXT,
    ADD COLUMN avatar_content_type  VARCHAR(100),
    ADD COLUMN avatar_updated_at    TIMESTAMP;

ALTER TABLE tenants
    ADD COLUMN allow_avatars        BOOLEAN;
