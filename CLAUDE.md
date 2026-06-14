# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**authmax** is a centralized multi-tenant authentication service built with Spring Boot 3.5.5 and Java 21. The service provides comprehensive authentication and user management for multiple client applications (tenants) with a shared user database.

**Tech Stack:**
- Spring Boot 3.5.5 (Web, Security, Data JPA, Validation, Mail, Actuator, OAuth2 Client)
- Java 21
- PostgreSQL database
- JWT authentication (using jjwt 0.12.5)
- Flyway for database migrations
- Maven build system
- Lombok for code generation
- BCrypt for password hashing

**Core Features:**
- **Multi-tenancy**: Single database with shared users, tenant-specific settings
- **Authentication Methods**: JWT (access/refresh tokens), OAuth 2.0 (Google, GitHub), API Keys
- **Token Validation API**: REST endpoint for client applications to validate tokens and get user UID
- **User Management**: Full lifecycle - registration, login/logout, profile management, password reset, email verification
- **2FA**: Email-based two-factor authentication (configurable per tenant)
- **Rate Limiting**: Login attempt tracking with configurable lockouts
- **Outbox Pattern**: Reliable email delivery with retry mechanism
- **Audit Logging**: Comprehensive security event tracking
- **Feature Flags**: Tenant-level configuration overrides

## Build & Run Commands

**Build the project:**
```bash
./mvnw clean install
```

**Run the application:**
```bash
# Production mode
./mvnw spring-boot:run

# Development mode (with test data)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=dev"
```

**Test users (dev profile only):**
- Regular user: `test@example.com` / `SecurePass123` (USER role)
- Admin user: `admin@example.com` / `AdminPass123` (TENANT_ADMIN role)
- Tenant: `default`

**Run tests:**
```bash
# All tests
./mvnw test

# Unit tests only
./mvnw test -Dtest=*Test

# Integration tests only
./mvnw test -Dtest=*IntegrationTest
```

**Run a single test class:**
```bash
./mvnw test -Dtest=ClassName
```

**Run a single test method:**
```bash
./mvnw test -Dtest=ClassName#methodName
```

**Package as JAR:**
```bash
./mvnw package
```

**Run packaged JAR:**
```bash
java -jar target/authmax-0.0.1-SNAPSHOT.jar
```

## Architecture & Structure

### Database Schema (13 Tables)

**Core Tables:**
1. `users` - User accounts (uid, email, password_hash, email_verified, first_name, last_name)
2. `tenants` - Client applications with settings (tenant_key, name, require_email_verification, require_2fa, jwt_ttl, etc.)
3. `user_tenants` - Many-to-many user-tenant relationship (role, two_fa_enabled, login history)
4. `refresh_tokens` - Long-lived tokens for refreshing access tokens (token, user_id, tenant_id, device tracking)

**Authentication Tables:**
5. `api_keys` - API keys for service integration (key_hash, tenant_id, scopes)
6. `oauth_providers` - OAuth2 provider configuration per tenant (provider_name, client_id, client_secret)
7. `oauth_connections` - User OAuth account links (user_id, provider, provider_user_id, tenant_id)

**Email & Security Tables:**
8. `email_verification_tokens` - Email verification tokens with expiry
9. `password_reset_tokens` - Password reset tokens with expiry
10. `two_factor_tokens` - 6-digit codes for 2FA via email
11. `login_attempts` - Login attempt tracking for rate limiting

**System Tables:**
12. `outbox_events` - Outbox pattern for reliable email delivery (PENDING/PROCESSING/COMPLETED/FAILED)
13. `audit_logs` - Security event audit trail (LOGIN, LOGOUT, PASSWORD_CHANGE, etc.)

### Package Structure

```
ru.hbb.authmax/
├── config/                 # Configuration classes
│   ├── SecurityConfig      # Spring Security setup (filters, CORS, stateless sessions)
│   ├── JwtConfig           # JWT settings (access/refresh TTL, secret, issuer)
│   ├── FeatureFlagConfig   # Global feature flags from env
│   ├── EmailConfig         # Email settings (from address, enabled flag)
│   ├── OutboxConfig        # Outbox pattern settings (retry, backoff)
│   └── AsyncConfig         # Async processing config (thread pool for emails)
│
├── entity/                 # JPA entities (currently: User, Tenant, UserTenant, RefreshToken)
│   └── (13 entities total planned)
│
├── repository/             # Spring Data JPA repositories
│   ├── UserRepository      # Find by email/UID, check active users
│   ├── TenantRepository    # Find by tenant_key, check active tenants
│   ├── UserTenantRepository # User-tenant relationships, access checks
│   └── RefreshTokenRepository # Token validation, revocation, cleanup
│
├── dto/                    # Data Transfer Objects
│   └── response/common/
│       ├── ApiResponse     # Generic success response wrapper
│       └── ErrorResponse   # Standard error response format
│
├── controller/             # REST API controllers (planned)
│   ├── AuthController      # /api/v1/auth/** - register, login, logout, password reset
│   ├── UserController      # /api/v1/user/** - profile management
│   ├── ValidationController # /api/v1/validate - token validation for clients
│   ├── TenantAdminController # /api/v1/admin/tenant/** - tenant management
│   └── OAuth2Controller    # /api/v1/oauth2/** - OAuth flow
│
├── service/                # Business logic (planned)
│   ├── auth/              # JwtService, PasswordService, AuthenticationService, TwoFactorService
│   ├── user/              # UserService, UserRegistrationService, EmailVerificationService, PasswordResetService
│   ├── tenant/            # TenantService, TenantContextService (ThreadLocal for current tenant)
│   ├── oauth/             # OAuth2Service, account linking
│   ├── apikey/            # ApiKeyService, generation/validation
│   ├── email/             # EmailService, templates
│   ├── outbox/            # OutboxService, OutboxDispatcher (scheduled)
│   └── audit/             # AuditService
│
├── security/               # Security components (planned)
│   ├── filter/            # JwtAuthenticationFilter, ApiKeyAuthenticationFilter, TenantContextFilter
│   ├── authentication/    # Custom authentication tokens
│   ├── oauth2/            # OAuth2 handlers
│   └── TenantContext      # ThreadLocal tenant holder
│
├── exception/              # Exception handling
│   ├── AuthmaxException   # Base exception with code and HTTP status
│   ├── AuthenticationException, UserNotFoundException, TenantNotFoundException
│   ├── InvalidTokenException, EmailNotVerifiedException, TwoFactorRequiredException
│   ├── RateLimitExceededException
│   └── GlobalExceptionHandler # @RestControllerAdvice for consistent error responses
│
└── util/                   # Utilities (planned)
    ├── TokenGenerator      # Secure token generation
    └── DateTimeUtils       # Date/time helpers
```

### Configuration Files

**application.properties:**
- Database connection (PostgreSQL)
- Flyway migrations setup
- JPA/Hibernate settings
- Logging levels
- Actuator endpoints
- JWT configuration (access-ttl, refresh-ttl, secret, issuer)
- Feature flags (2fa-email, require-email-verify, allow-change-*)
- Email configuration (from-address, from-name, enabled)
- Outbox configuration (retry logic, backoff multiplier)

**env file:**
Environment variable mappings for:
- JWT secrets and TTLs
- Feature flags (global defaults)
- Email SMTP settings
- Outbox retry configuration
- Admin registration key

## Current Implementation Status

### ✅ Phase 1: Foundation (COMPLETED)

**1. Database Schema**
- Created Flyway migration: `V1__initial_schema.sql`
- All 13 tables with proper indexes, foreign keys, and triggers
- Initial data: Default tenant seeded
- Auto-update triggers for `updated_at` columns

**2. Core Entities (4/13 completed)**
- ✅ `User` - User accounts with UUID, email verification, soft delete
- ✅ `Tenant` - Multi-tenant configuration with settings
- ✅ `UserTenant` - Many-to-many relationship with roles and 2FA settings
- ✅ `RefreshToken` - Token management with device tracking and revocation
- 🔲 Remaining entities: ApiKey, OAuthProvider, OAuthConnection, EmailVerificationToken, PasswordResetToken, TwoFactorToken, LoginAttempt, OutboxEvent, AuditLog

**3. Repositories (4/13 completed)**
- ✅ `UserRepository` - Find by email/UID, active user checks
- ✅ `TenantRepository` - Find by tenant_key, active tenant checks
- ✅ `UserTenantRepository` - Relationship queries, access validation
- ✅ `RefreshTokenRepository` - Token validation, bulk revocation, cleanup
- 🔲 Remaining repositories for other entities

**4. Configuration Classes**
- ✅ `JwtConfig` - JWT settings loaded from env (access/refresh TTL, secret, issuer)
- ✅ `FeatureFlagConfig` - Global feature flags (2FA, email verification, profile changes)
- ✅ `EmailConfig` - Email settings (from address, enabled flag)
- ✅ `OutboxConfig` - Outbox pattern settings (retry logic, exponential backoff)
- ✅ `AsyncConfig` - Thread pool for async processing (email, outbox)

**5. Security Configuration**
- ✅ `SecurityConfig` - Basic setup with:
  - Stateless session management (JWT-based)
  - CORS configuration
  - CSRF disabled (stateless API)
  - Public endpoints: `/api/v1/auth/**`, `/api/v1/oauth2/**`, actuator health
  - BCrypt password encoder (cost factor: 12)
  - TODO: Add JWT and API key authentication filters

**6. Exception Handling**
- ✅ `AuthmaxException` - Base exception with error code and HTTP status
- ✅ 7 specific exceptions:
  - `AuthenticationException` (401)
  - `UserNotFoundException` (404)
  - `TenantNotFoundException` (404)
  - `InvalidTokenException` (401)
  - `EmailNotVerifiedException` (403)
  - `TwoFactorRequiredException` (403 with challengeId)
  - `RateLimitExceededException` (429 with retryAfter)
- ✅ `GlobalExceptionHandler` - Centralized error handling with consistent response format
- ✅ `ErrorResponse` & `ApiResponse` - Standard DTOs for all API responses

### 🔲 Phase 2: JWT Authentication (Next Steps)

**Step 6: JWT Service**
- Implement JWT token generation and validation
- Use jjwt library with HS512 algorithm
- Include claims: sub (UID), email, tenant, roles, exp, iat, iss
- Methods: `generateAccessToken()`, `generateRefreshToken()`, `validateToken()`, `extractClaims()`

**Step 7: Password Service**
- Implement password hashing with BCrypt
- Password strength validation (min length, complexity)
- Methods: `hashPassword()`, `verifyPassword()`, `validatePasswordStrength()`

**Step 8: User Registration**
- Create DTOs: `RegisterRequest`, `AuthResponse`
- Implement `UserRegistrationService`
- Create `AuthController` with POST `/api/v1/auth/register`
- Generate email verification token
- Store in outbox for async sending

**Step 9: JWT Authentication Filter**
- Implement `JwtAuthenticationFilter` extending OncePerRequestFilter
- Extract JWT from `Authorization: Bearer` header
- Validate token and load user details
- Set SecurityContext with authentication
- Add to SecurityConfig filter chain

**Step 10: Login Endpoint**
- Implement `AuthenticationService.login()`
- Validate email/password
- Check email verification requirement (from tenant settings)
- Check 2FA requirement
- Generate access + refresh tokens
- Store refresh token in DB
- Add POST `/api/v1/auth/login` endpoint

### 🔲 Remaining Phases (3-10)

**Phase 3: Email Verification** (Steps 11-13)
- Email service, outbox pattern implementation, verification flow

**Phase 4: Multi-tenancy** (Steps 14-17)
- Tenant context, tenant-aware authentication, admin API

**Phase 5: User Management** (Steps 18-20)
- Profile management, password reset, logout/refresh

**Phase 6: Token Validation API** (Steps 21-22)
- API key authentication, validation endpoint for client apps

**Phase 7: 2FA** (Steps 23-24)
- Email-based 2FA implementation, flow integration

**Phase 8: OAuth2** (Steps 25-27)
- OAuth2 configuration, flow implementation, account linking

**Phase 9: Audit & Monitoring** (Steps 28-29)
- Audit logging, health checks, metrics

**Phase 10: Testing & Docs** (Steps 30-31)
- Integration tests, API documentation with Swagger

## REST API Design (Planned)

### Public Authentication API (`/api/v1/auth/*`)
- `POST /register` - User registration (tenantKey, email, password, firstName, lastName)
- `POST /login` - Login (tenantKey, email, password) → returns access + refresh tokens
- `POST /login/2fa` - Complete 2FA challenge (challengeId, code)
- `POST /refresh` - Refresh access token (refreshToken)
- `POST /logout` - Logout and revoke refresh token
- `POST /forgot-password` - Request password reset email
- `POST /reset-password` - Reset password with token
- `POST /verify-email` - Verify email with token
- `POST /resend-verification` - Resend verification email

### OAuth2 API (`/api/v1/oauth2/*`)
- `GET /authorize/{provider}?tenant={tenantKey}` - Initiate OAuth flow (Google, GitHub)
- `GET /callback/{provider}` - OAuth callback (handled by Spring Security)

### Token Validation API (`/api/v1/validate`)
- `POST /validate` - Validate JWT token for client applications
  - Auth: `X-API-Key` or service token
  - Request: `{token, tenantKey}`
  - Response: `{valid, userUid, email, tenantKey, roles, expiresAt}` or `{valid: false, reason}`

### User Profile API (`/api/v1/user/*`) - Requires JWT
- `GET /profile` - Get current user profile
- `PUT /profile` - Update profile (firstName, lastName)
- `PUT /email` - Change email (requires verification)
- `PUT /password` - Change password
- `POST /2fa/enable` - Enable 2FA
- `POST /2fa/verify` - Verify and complete 2FA setup
- `DELETE /2fa` - Disable 2FA

### Tenant Admin API (`/api/v1/admin/tenant/*`) - Requires TENANT_ADMIN role
- `POST /` - Create new tenant
- `GET /{tenantKey}` - Get tenant details
- `PUT /{tenantKey}` - Update tenant settings
- `GET /{tenantKey}/users` - List users in tenant
- `POST /{tenantKey}/api-keys` - Create API key
- `GET /{tenantKey}/api-keys` - List API keys
- `DELETE /{tenantKey}/api-keys/{keyId}` - Revoke API key
- `POST /{tenantKey}/oauth/providers` - Configure OAuth provider
- `GET /{tenantKey}/oauth/providers` - List OAuth providers

## Development Notes

**Multi-tenancy Architecture:**
- **Tenant Resolution Order:**
  1. JWT claim `tenant` (authenticated endpoints)
  2. Request body `tenantKey` (public endpoints like login, register)
  3. API key lookup (validation endpoint)
- **Filter Chain Order:**
  1. `TenantContextFilter` - Extract and store tenant in ThreadLocal
  2. `JwtAuthenticationFilter` - Validate JWT and set SecurityContext
  3. `ApiKeyAuthenticationFilter` - Validate API key for service calls
- **Data Isolation:** All queries automatically filter by `tenant_id`

**Security Best Practices:**
- JWT access tokens are stateless and short-lived (15 min default)
- Refresh tokens are stored in DB and can be revoked
- BCrypt with cost factor 12 for password hashing
- Rate limiting on login attempts (configurable per tenant)
- HTTPS required in production
- CORS configured per tenant
- Audit logging for security events

**Lombok:**
The project uses Lombok for reducing boilerplate. The annotation processor is configured in the Maven compiler plugin. Make sure your IDE has Lombok plugin installed and annotation processing enabled.

**Database:**
PostgreSQL is required. Configure connection details via application.properties or environment variables (DB_USERNAME, DB_PASSWORD).

**Environment Configuration:**
The `env` file documents all available configuration options. When implementing features, respect these settings:
- Global defaults in `env` file (APP_FEATURE_*, APP_JWT_*, etc.)
- Tenant-specific overrides in `tenants` table (nullable columns)
- Priority: Tenant DB setting > Global env setting > Default value

**Outbox Pattern:**
The application uses the outbox pattern for reliable email delivery:
1. Create `OutboxEvent` in same transaction as business logic
2. Background `OutboxDispatcher` scheduled task processes pending events
3. Exponential backoff retry on failures (configurable max retries)
4. Status: PENDING → PROCESSING → COMPLETED/FAILED

**OAuth2 Integration:**
- Dynamic provider configuration from database (`oauth_providers` table)
- Tenant-specific OAuth settings (client_id, client_secret per tenant)
- Account linking strategies:
  - First OAuth login: Create user + OAuth connection
  - Existing user: Link OAuth to existing account by email
  - Returning user: Find by (provider, provider_user_id)
  - Email conflict: Require manual linking (security)

## Testing

### Test Coverage (Phase 1 - Foundation)

**Comprehensive test suite с 100% покрытием реализованной функциональности:**

**Test Infrastructure:**
- JUnit 5 для unit и integration тестов
- Spring Boot Test для интеграционных тестов
- Testcontainers с реальной PostgreSQL (не H2 эмуляция)
- AssertJ для fluent assertions
- Mockito для моков

**Test Structure:**
```
src/test/java/ru/hbb/authmax/
├── entity/          # Unit тесты для JPA entities (4 класса, ~25 тестов)
├── repository/      # Integration тесты с Testcontainers (4 класса, 32 теста)
├── config/          # Configuration тесты (5 классов, 11 тестов)
├── exception/       # Exception handler тесты (2 класса, 18 тестов)
└── integration/     # BaseIntegrationTest для общей инфраструктуры
```

**Statistics:**
- **15 test classes** covering 21 production classes
- **~86 tests** total
- **100% coverage** of Phase 1 components

**Running Tests:**
```bash
# All tests
./mvnw test

# Specific test class
./mvnw test -Dtest=UserRepositoryTest

# Specific test method
./mvnw test -Dtest=UserRepositoryTest#shouldSaveAndFindUserByEmail
```

**Test Details:**
- **Entity Tests**: Бизнес-логика, методы-хелперы, валидация
- **Repository Tests**: CRUD операции, сложные queries, indexes с реальной БД
- **Configuration Tests**: Загрузка properties, BCrypt encoder
- **Exception Tests**: Централизованная обработка ошибок, consistent responses

Подробная документация: **TESTING.md** (на русском)

## Integration Guide

### Документация по интеграции клиентских приложений

Полная документация по интеграции с AuthMax для различных типов приложений:

**Основной документ: INTEGRATION.md (на русском)**

**Что включено:**
- 📋 Концепция Multi-tenancy и Tenant'ов
- 🔧 Регистрация Tenant и получение API ключа
- 💻 Frontend интеграция (React, Vue.js примеры)
  - Регистрация и логин
  - Хранение токенов (безопасно!)
  - Обновление access token
  - Logout
  - OAuth 2.0 flow (Google, GitHub)
  - Обработка 2FA
  - Обработка всех типов ошибок
- 🖥️ Backend интеграция (Node.js, Python, Java примеры)
  - Валидация токенов через POST /api/v1/validate
  - Middleware/Decorators для защищенных endpoints
  - Кеширование результатов валидации
- 🔒 Безопасность и Best Practices
  - Где и как хранить токены
  - HTTPS, CORS, XSS protection
  - Безопасное хранение API ключей
- ⚠️ Rate Limiting и обработка ошибок
- 📊 Мониторинг и логирование
- 🐛 Troubleshooting guide
- ✅ Integration checklist

**Быстрый старт:**
```bash
# 1. Зарегистрировать tenant
POST /api/v1/admin/tenant

# 2. Получить API ключ
POST /api/v1/admin/tenant/{tenantKey}/api-keys

# 3. Frontend: Login
POST /api/v1/auth/login
{
  "tenantKey": "myapp-web",
  "email": "user@example.com",
  "password": "password"
}

# 4. Backend: Валидация токена
POST /api/v1/validate
Headers: X-API-Key: ak_live_xxx
{
  "token": "jwt_token_here",
  "tenantKey": "myapp-web"
}
```