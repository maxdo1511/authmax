-- Seed default tenant for testing and development

INSERT INTO tenants (
    tenant_key,
    name,
    description,
    is_active,
    require_email_verification,
    allow_registration,
    allow_password_auth,
    allow_oauth,
    require_2fa,
    allow_api_key_auth,
    jwt_access_ttl_seconds,
    jwt_refresh_ttl_seconds,
    email_verification_ttl_hours,
    password_reset_ttl_hours,
    max_login_attempts,
    lockout_duration_minutes,
    created_at
) VALUES (
    'default',
    'Default Tenant',
    'Default tenant for testing and development',
    true,
    true,  -- require_email_verification
    true,  -- allow_registration
    true,  -- allow_password_auth
    true,  -- allow_oauth
    false, -- require_2fa
    true,  -- allow_api_key_auth
    900,   -- jwt_access_ttl_seconds (15 minutes)
    2592000, -- jwt_refresh_ttl_seconds (30 days)
    24,    -- email_verification_ttl_hours
    2,     -- password_reset_ttl_hours
    5,     -- max_login_attempts
    30,    -- lockout_duration_minutes
    NOW()
) ON CONFLICT (tenant_key) DO NOTHING;
