-- AuthMax Initial Database Schema
-- Version: 1.0
-- Description: Creates all tables for multi-tenant authentication service

-- =====================================================
-- CORE TABLES
-- =====================================================

-- Users table: Core user accounts
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    uid UUID UNIQUE NOT NULL DEFAULT gen_random_uuid(),
    email VARCHAR(255) UNIQUE NOT NULL,
    email_verified BOOLEAN DEFAULT FALSE,
    password_hash VARCHAR(255), -- nullable for OAuth-only users
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_login_at TIMESTAMP,
    is_active BOOLEAN DEFAULT TRUE,
    is_deleted BOOLEAN DEFAULT FALSE,
    deleted_at TIMESTAMP
);

CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_uid ON users(uid);
CREATE INDEX idx_users_active ON users(is_active, is_deleted);

-- Tenants table: Client applications
CREATE TABLE tenants (
    id BIGSERIAL PRIMARY KEY,
    tenant_key VARCHAR(100) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),

    -- Tenant-specific settings (override global)
    require_email_verification BOOLEAN,
    allow_registration BOOLEAN DEFAULT TRUE,
    allow_password_auth BOOLEAN DEFAULT TRUE,
    allow_oauth BOOLEAN DEFAULT FALSE,
    require_2fa BOOLEAN,
    allow_api_key_auth BOOLEAN DEFAULT FALSE,

    -- Token settings (can override global)
    jwt_access_ttl_seconds INTEGER,
    jwt_refresh_ttl_seconds INTEGER,

    -- Email verification settings
    email_verification_ttl_hours INTEGER DEFAULT 24,
    password_reset_ttl_hours INTEGER DEFAULT 2,

    -- Rate limiting
    max_login_attempts INTEGER DEFAULT 5,
    lockout_duration_minutes INTEGER DEFAULT 30
);

CREATE INDEX idx_tenants_key ON tenants(tenant_key);
CREATE INDEX idx_tenants_active ON tenants(is_active);

-- User-Tenant relationship: Many-to-many with additional attributes
CREATE TABLE user_tenants (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    role VARCHAR(50) NOT NULL DEFAULT 'USER', -- USER, ADMIN, TENANT_ADMIN
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    first_login_at TIMESTAMP,
    last_login_at TIMESTAMP,

    -- 2FA settings per tenant
    two_fa_enabled BOOLEAN DEFAULT FALSE,
    two_fa_secret VARCHAR(255),

    UNIQUE(user_id, tenant_id)
);

CREATE INDEX idx_user_tenants_user ON user_tenants(user_id);
CREATE INDEX idx_user_tenants_tenant ON user_tenants(tenant_id);
CREATE INDEX idx_user_tenants_active ON user_tenants(user_id, tenant_id, is_active);

-- =====================================================
-- AUTHENTICATION TABLES
-- =====================================================

-- Refresh tokens: Long-lived tokens for token refresh
CREATE TABLE refresh_tokens (
    id BIGSERIAL PRIMARY KEY,
    token VARCHAR(512) UNIQUE NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    revoked BOOLEAN DEFAULT FALSE,
    revoked_at TIMESTAMP,

    -- Device tracking
    device_id VARCHAR(255),
    user_agent TEXT,
    ip_address VARCHAR(45)
);

CREATE INDEX idx_refresh_tokens_token ON refresh_tokens(token) WHERE NOT revoked;
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_expiry ON refresh_tokens(expires_at) WHERE NOT revoked;

-- API Keys: Service-to-service authentication
CREATE TABLE api_keys (
    id BIGSERIAL PRIMARY KEY,
    key_hash VARCHAR(255) UNIQUE NOT NULL,
    key_prefix VARCHAR(20) NOT NULL, -- First 10 chars for display (e.g., "ak_live_xxx")
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL, -- creator
    name VARCHAR(255) NOT NULL,
    description TEXT,
    scopes TEXT[], -- array of allowed scopes (e.g., ['validate_token', 'admin'])
    is_active BOOLEAN DEFAULT TRUE,
    expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_used_at TIMESTAMP
);

CREATE INDEX idx_api_keys_hash ON api_keys(key_hash) WHERE is_active;
CREATE INDEX idx_api_keys_tenant ON api_keys(tenant_id);
CREATE INDEX idx_api_keys_prefix ON api_keys(key_prefix);

-- =====================================================
-- OAUTH2 TABLES
-- =====================================================

-- OAuth Providers: OAuth2 provider configuration per tenant
CREATE TABLE oauth_providers (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    provider_name VARCHAR(50) NOT NULL, -- GOOGLE, GITHUB, MICROSOFT, etc.
    client_id VARCHAR(255) NOT NULL,
    client_secret VARCHAR(255) NOT NULL,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),

    -- Provider-specific config
    authorization_uri TEXT,
    token_uri TEXT,
    user_info_uri TEXT,
    scopes TEXT[],

    UNIQUE(tenant_id, provider_name)
);

CREATE INDEX idx_oauth_providers_tenant ON oauth_providers(tenant_id);
CREATE INDEX idx_oauth_providers_active ON oauth_providers(tenant_id, is_active);

-- OAuth Connections: User's OAuth account links
CREATE TABLE oauth_connections (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(50) NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    email VARCHAR(255),
    access_token TEXT,
    refresh_token TEXT,
    expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),

    UNIQUE(provider, provider_user_id, tenant_id)
);

CREATE INDEX idx_oauth_connections_user ON oauth_connections(user_id);
CREATE INDEX idx_oauth_connections_provider ON oauth_connections(provider, provider_user_id);
CREATE INDEX idx_oauth_connections_tenant ON oauth_connections(tenant_id);

-- =====================================================
-- EMAIL VERIFICATION & PASSWORD RESET TABLES
-- =====================================================

-- Email Verification Tokens
CREATE TABLE email_verification_tokens (
    id BIGSERIAL PRIMARY KEY,
    token VARCHAR(255) UNIQUE NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    used_at TIMESTAMP,
    is_used BOOLEAN DEFAULT FALSE
);

CREATE INDEX idx_email_verification_token ON email_verification_tokens(token) WHERE NOT is_used;
CREATE INDEX idx_email_verification_user ON email_verification_tokens(user_id);
CREATE INDEX idx_email_verification_expiry ON email_verification_tokens(expires_at) WHERE NOT is_used;

-- Password Reset Tokens
CREATE TABLE password_reset_tokens (
    id BIGSERIAL PRIMARY KEY,
    token VARCHAR(255) UNIQUE NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    used_at TIMESTAMP,
    is_used BOOLEAN DEFAULT FALSE
);

CREATE INDEX idx_password_reset_token ON password_reset_tokens(token) WHERE NOT is_used;
CREATE INDEX idx_password_reset_user ON password_reset_tokens(user_id);
CREATE INDEX idx_password_reset_expiry ON password_reset_tokens(expires_at) WHERE NOT is_used;

-- =====================================================
-- TWO-FACTOR AUTHENTICATION TABLES
-- =====================================================

-- Two-Factor Authentication Tokens (email-based codes)
CREATE TABLE two_factor_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    code VARCHAR(10) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    verified_at TIMESTAMP,
    is_verified BOOLEAN DEFAULT FALSE
);

CREATE INDEX idx_2fa_tokens_user_tenant ON two_factor_tokens(user_id, tenant_id) WHERE NOT is_verified;
CREATE INDEX idx_2fa_tokens_expiry ON two_factor_tokens(expires_at) WHERE NOT is_verified;
CREATE INDEX idx_2fa_tokens_code ON two_factor_tokens(code, user_id, tenant_id) WHERE NOT is_verified;

-- =====================================================
-- RATE LIMITING & SECURITY TABLES
-- =====================================================

-- Login Attempts: Track login attempts for rate limiting
CREATE TABLE login_attempts (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    ip_address VARCHAR(45),
    success BOOLEAN NOT NULL,
    attempted_at TIMESTAMP NOT NULL DEFAULT NOW(),
    failure_reason VARCHAR(100)
);

CREATE INDEX idx_login_attempts_email_tenant ON login_attempts(email, tenant_id, attempted_at);
CREATE INDEX idx_login_attempts_ip ON login_attempts(ip_address, attempted_at);

-- =====================================================
-- OUTBOX PATTERN TABLE
-- =====================================================

-- Outbox Events: Reliable message/email delivery
CREATE TABLE outbox_events (
    id BIGSERIAL PRIMARY KEY,
    aggregate_type VARCHAR(100) NOT NULL, -- USER, TENANT, etc.
    aggregate_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(100) NOT NULL, -- EMAIL_VERIFICATION_REQUESTED, PASSWORD_RESET_REQUESTED, etc.
    payload JSONB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMP,
    retry_count INTEGER DEFAULT 0,
    max_retry INTEGER DEFAULT 10,
    next_retry_at TIMESTAMP,
    status VARCHAR(20) DEFAULT 'PENDING', -- PENDING, PROCESSING, COMPLETED, FAILED
    error_message TEXT
);

CREATE INDEX idx_outbox_pending ON outbox_events(status, next_retry_at) WHERE status IN ('PENDING', 'FAILED');
CREATE INDEX idx_outbox_created ON outbox_events(created_at);
CREATE INDEX idx_outbox_aggregate ON outbox_events(aggregate_type, aggregate_id);

-- =====================================================
-- AUDIT LOG TABLE
-- =====================================================

-- Audit Logs: Track important security events
CREATE TABLE audit_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    tenant_id BIGINT REFERENCES tenants(id) ON DELETE SET NULL,
    action VARCHAR(100) NOT NULL, -- LOGIN, LOGOUT, PASSWORD_CHANGE, EMAIL_CHANGE, 2FA_ENABLE, etc.
    resource_type VARCHAR(100),
    resource_id VARCHAR(255),
    ip_address VARCHAR(45),
    user_agent TEXT,
    details JSONB,
    success BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_user ON audit_logs(user_id, created_at);
CREATE INDEX idx_audit_logs_tenant ON audit_logs(tenant_id, created_at);
CREATE INDEX idx_audit_logs_action ON audit_logs(action, created_at);
CREATE INDEX idx_audit_logs_created ON audit_logs(created_at);

-- =====================================================
-- INITIAL DATA
-- =====================================================

-- Insert default tenant for testing/development
INSERT INTO tenants (tenant_key, name, description, allow_registration, allow_password_auth, allow_oauth)
VALUES ('default', 'Default Application', 'Default tenant for development and testing', true, true, false);

-- =====================================================
-- FUNCTIONS & TRIGGERS
-- =====================================================

-- Function to update updated_at timestamp
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Trigger for users table
CREATE TRIGGER update_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Trigger for tenants table
CREATE TRIGGER update_tenants_updated_at
    BEFORE UPDATE ON tenants
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Trigger for oauth_providers table
CREATE TRIGGER update_oauth_providers_updated_at
    BEFORE UPDATE ON oauth_providers
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Trigger for oauth_connections table
CREATE TRIGGER update_oauth_connections_updated_at
    BEFORE UPDATE ON oauth_connections
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
