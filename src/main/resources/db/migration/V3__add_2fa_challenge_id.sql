-- Add challenge_id to two_factor_tokens.
-- challenge_id is a random UUID returned to the client so it can complete the 2FA flow
-- without knowing the actual short numeric code (which is delivered via email).

ALTER TABLE two_factor_tokens
    ADD COLUMN challenge_id VARCHAR(64);

-- Backfill existing rows (only relevant in dev — production has no rows yet).
UPDATE two_factor_tokens
SET challenge_id = gen_random_uuid()::text
WHERE challenge_id IS NULL;

ALTER TABLE two_factor_tokens
    ALTER COLUMN challenge_id SET NOT NULL,
    ADD CONSTRAINT uq_two_factor_tokens_challenge_id UNIQUE (challenge_id);

CREATE INDEX idx_2fa_tokens_challenge ON two_factor_tokens(challenge_id) WHERE NOT is_verified;
