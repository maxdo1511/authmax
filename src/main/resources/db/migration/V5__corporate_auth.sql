-- Corporate authentication features:
--   * Cookie-based token delivery (per-tenant), with a self-service allow-list of web origins
--     from which cookie auth is accepted (used for CSRF Origin validation).
--   * Registration policy: OPEN / DOMAIN_WHITELIST / INVITE_ONLY / DISABLED, plus an
--     email-domain allow-list and email invitations.
--   * Auto-join: users whose email domain matches the allow-list are attached to the tenant
--     on first authentication.

-- ---- tenants: new policy columns ------------------------------------------------------------
ALTER TABLE tenants
    ADD COLUMN auth_delivery       VARCHAR(16)  NOT NULL DEFAULT 'HEADER',
    ADD COLUMN registration_mode   VARCHAR(32)  NOT NULL DEFAULT 'OPEN',
    ADD COLUMN auto_join_by_domain BOOLEAN      NOT NULL DEFAULT FALSE;

-- Carry forward the legacy allow_registration flag into the new mode.
UPDATE tenants SET registration_mode = 'DISABLED' WHERE allow_registration = FALSE;

-- ---- per-tenant email-domain allow-list -----------------------------------------------------
CREATE TABLE tenant_email_domains (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    domain      VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW(),
    UNIQUE (tenant_id, domain)
);

CREATE INDEX idx_tenant_email_domains_tenant ON tenant_email_domains(tenant_id);

-- ---- per-tenant cookie origin allow-list (for cookie auth / CSRF) ----------------------------
CREATE TABLE tenant_cookie_origins (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    origin      VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW(),
    UNIQUE (tenant_id, origin)
);

CREATE INDEX idx_tenant_cookie_origins_tenant ON tenant_cookie_origins(tenant_id);

-- ---- email invitations (for INVITE_ONLY tenants) --------------------------------------------
CREATE TABLE tenant_invitations (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    email       VARCHAR(255) NOT NULL,
    role        VARCHAR(50)  NOT NULL DEFAULT 'USER',
    token       VARCHAR(255) NOT NULL UNIQUE,
    status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING', -- PENDING / ACCEPTED / REVOKED
    invited_by  VARCHAR(255),
    expires_at  TIMESTAMP    NOT NULL,
    accepted_at TIMESTAMP,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tenant_invitations_token  ON tenant_invitations(token);
CREATE INDEX idx_tenant_invitations_lookup ON tenant_invitations(tenant_id, email, status);
