-- Per-user JWT generation counter. Embedded into every issued access token as the `tv` claim.
-- Bumping the column instantly invalidates all currently-issued tokens for that user, which
-- is how `POST /api/v1/user/logout-all` enforces "logout from all devices".

ALTER TABLE users
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;
