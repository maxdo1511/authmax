# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**authmax** is a centralized, multi-tenant authentication service (Spring Boot 3.5.5 / Java 21).
One deployment serves many client applications ("tenants") from a shared user database. Each tenant
has its own JWT TTLs, 2FA / email-verification policy, OAuth providers, and API keys, but users live
in one `users` table and may belong to multiple tenants with different roles.

The service is **fully implemented and operational** — not a skeleton. All 13 entities/repositories,
6 controllers, the full service layer, security filter chain, OAuth flows, the outbox email pipeline,
and a static super-admin dashboard exist and have test coverage.

**Tech stack:** Spring Boot 3.5.5 (Web, Security, Data JPA, Validation, Mail, Actuator, OAuth2 Client),
Java 21, PostgreSQL 15+, JJWT 0.12.5 (HS512), Flyway, Maven, Lombok, BCrypt. Tests use Testcontainers
with real PostgreSQL.

Primary user-facing docs are in Russian: `README.md` (quick start, FAQ), `INTEGRATION.md` (client
integration), `TESTING.md` (test suite). Read these for usage details and end-to-end examples.

## Build, Run, Test

```bash
./mvnw clean install            # build
./mvnw spring-boot:run          # run (prod profile)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=dev"  # dev + seed data
./mvnw package                  # jar → target/authmax-0.0.1-SNAPSHOT.jar

./mvnw test                     # all tests (requires Docker — Testcontainers spins up PostgreSQL)
./mvnw test -Dtest="*Test"            # unit tests
./mvnw test -Dtest="*IntegrationTest" # integration tests
./mvnw test -Dtest=JwtServiceTest                       # single class
./mvnw test -Dtest=JwtServiceTest#shouldGenerateValidAccessToken  # single method
```

PostgreSQL is required to run (and Docker to test). `docker-compose up -d` starts a local Postgres;
copy `env.example` → `env` before running. The **dev profile** seeds test users via
`TestDataInitializer` — `test@example.com / SecurePass123` (USER) and `admin@example.com / AdminPass123`
(TENANT_ADMIN), tenant `default`.

## Architecture

### Request pipeline (the core of the system)

Every request passes through three custom filters, registered in `SecurityConfig` before
`UsernamePasswordAuthenticationFilter` (order matters):

1. **`TenantContextFilter`** — resolves the current tenant and stores it in `TenantContext`
   (a `ThreadLocal`). Resolution order: JWT `tenant` claim → request body `tenantKey` → `X-Tenant-Key`
   header → API-key lookup.
2. **`JwtAuthenticationFilter`** — parses `Authorization: Bearer`, validates the JWT, builds an
   `AuthmaxPrincipal`, sets the `SecurityContext`. **Invalid tokens are silently ignored** — the filter
   never rejects; `authorizeHttpRequests` rejects later if the endpoint required auth.
3. **`ApiKeyAuthenticationFilter`** — validates `X-API-Key` for service-to-service calls (the
   `/api/v1/validate` endpoint).
4. **`CookieCsrfFilter`** — runs after authentication; for requests authenticated via cookie (see
   *Corporate authentication* below) it enforces a CSRF Origin check on state-changing methods.
   Header-authenticated and safe-method requests pass through untouched.

Because filters fail open, authorization is enforced purely by the security rules and
`@PreAuthorize` (method security is enabled). Public paths and POST-only "bootstrap" paths are
**configuration-driven** via `app.security.public-paths` / `app.security.bootstrap-paths` — adding a
public endpoint means updating properties, not editing `SecurityConfig`.

### Token versioning (non-obvious invalidation mechanism)

JWTs carry a `tv` (token-version) claim. `JwtAuthenticationFilter` rejects a user token whose `tv`
doesn't match `users.token_version` in the DB (cached briefly by `TokenVersionService`,
`app.security.token-version-cache-ttl-seconds`). Incrementing a user's `token_version` (e.g. on
password change / logout-all) instantly invalidates all their outstanding access tokens without a
blocklist. **SUPER_ADMIN tokens bypass this check** — they are self-contained and have no `users` row.

### Two distinct admin tiers

- **TENANT_ADMIN** — a normal user (in `users` / `user_tenants`) with the `TENANT_ADMIN` role; manages
  one tenant via `/api/v1/admin/tenant/**` (`TenantAdminController`).
- **SUPER_ADMIN** — operator credentials from `app.superadmin.*` (no DB row). Logs in at
  `/api/v1/admin/super/login` for a self-contained JWT, powering the static dashboard at `/admin/`
  (`SuperAdminController`, served from `src/main/resources/static/admin/`). Set
  `APP_SUPERADMIN_USERNAME` blank to disable the dashboard entirely.

### Outbox email pipeline

Email is never sent inline. Services persist an `OutboxEvent` (status PENDING) in the same transaction
as the business change. `OutboxDispatcher` (scheduled, `app.outbox.dispatcher-fixed-rate-ms`) polls
pending events and routes each to an `OutboxHandler` (registered by type in `OutboxEventTypes` /
`EmailOutboxHandlers`) with exponential-backoff retry. The actual `EmailService` has two
implementations chosen by config: `SmtpEmailService` (real SMTP) and `LoggingEmailService`
(`app.email.enabled=false`, logs instead of sending). Templates render via `EmailTemplateRenderer`.

### OAuth provider adapters

OAuth is pluggable, not hardcoded to Spring's auto-config. `OAuthAdapterRegistry` holds
`OAuthProviderAdapter` implementations (`GoogleProviderAdapter`, `GithubProviderAdapter`,
`YandexProviderAdapter`), each normalizing provider responses to `OAuthUserInfo`. Provider
**credentials are stored per-tenant in the DB** (`oauth_providers`), not in `application.properties`.
Flow lives in `OAuth2Service` / `OAuth2Controller`: `/api/v1/oauth2/authorize/{provider}?tenant=...`
→ provider → `/api/v1/oauth2/callback/{provider}`; tokens are returned to the browser as a URL
fragment on the configured post-login redirect. Account linking is by email.

### Corporate authentication (per-tenant)

Three opt-in capabilities, all configured per tenant via `/api/v1/admin/tenant/**` and resolved
through `RegistrationPolicyService` (shared by password and OAuth flows so both stay consistent):

- **Token delivery** (`tenants.auth_delivery` = `HEADER` | `COOKIE`). `HEADER` is the default and
  unchanged: tokens in the JSON body, sent back via `Authorization: Bearer`. `COOKIE` makes
  login/refresh/2FA/OAuth set **HttpOnly** cookies (`AuthCookieWriter`) — the refresh token lives
  *only* in a cookie (stripped from the body), the access token is set as a cookie too.
  `JwtAuthenticationFilter` reads the access token from the cookie when no Authorization header is
  present. Cookie auth is intended for **same-site** web apps; cross-origin clients keep using the
  header. The allowed web origins are a self-service per-tenant list (`tenant_cookie_origins`) used
  by `CookieCsrfFilter` for Origin validation. CSRF protection is on by default
  (`app.security.cookie.csrf-protection`).
- **Registration policy** (`tenants.registration_mode` = `OPEN` | `DOMAIN_WHITELIST` |
  `INVITE_ONLY` | `DISABLED`). Enforced on every account-creation path (password `register` *and*
  first OAuth login), never on login of existing members. The legacy `allow_registration=false`
  flag is honored as `DISABLED`. `DOMAIN_WHITELIST` gates on `tenant_email_domains`; `INVITE_ONLY`
  requires a valid token from `tenant_invitations` (admin-issued, emailed via the outbox; accepting
  pre-verifies the email and grants the invite's role).
- **Auto-join** (`tenants.auto_join_by_domain`). A user who authenticates against a tenant they're
  not yet a member of is auto-granted membership when their email domain matches the allow-list,
  instead of being rejected.

### Profile avatars

One global avatar per user (stored in Yandex Object Storage, S3-compatible). The feature is
independently enable-able at the global level (`APP_AVATAR_ENABLED`) and toggled per-tenant via the
`allow_avatars` DB column (three-level precedence: tenant DB nullable > `APP_AVATAR_ENABLED` env >
hardcoded `false`). Tenant admins flip it with `PUT /api/v1/admin/tenant/{tenantKey}` `{"allowAvatars": true}`.

Config group: `app.avatar.*` (`AvatarProperties` record). Key sub-trees:
- `app.avatar.s3.*` — bucket, region, credentials, public-base-url, presign-ttl-seconds,
  `access-mode` (`PUBLIC` permanent URL | `PRESIGNED` time-limited signed URL)
- `app.avatar.crop.*` — enabled, width (512), height (512), output-format (png)

Implementation lives in `service/avatar/`: `AvatarService` (orchestrates), `S3AvatarStorageService`
(implements `AvatarStorageService` — put/delete/url), `AvatarImageProcessor` (crop/resize via ImageIO).
`AvatarController` exposes `POST/GET/DELETE /api/v1/user/avatar` (multipart `file`).

`avatarUrl` is surfaced in two responses (DB lookup, not JWT claim, so always current):
- `GET /api/v1/user/profile` — when avatar exists and feature enabled for that tenant
- `POST /api/v1/validate` (service-to-service) — same condition

Schema: migration `V6` adds `avatar_key`, `avatar_content_type`, and `avatar_updated_at` columns to
`users` (the URL is derived at read-time from the key, never stored).

### Layers & packages (`ru.hbb.authmax`)

`controller/` (6: Auth, User, Validation, TenantAdmin, OAuth2, SuperAdmin) → `service/` (subpackaged
by domain: `auth`, `user`, `tenant`, `oauth`, `apikey`, `email`, `outbox`, `audit`) → `repository/`
(13 Spring Data JPA) → `entity/` (13 JPA entities). Cross-cutting: `security/` (filters, `TenantContext`,
`AuthmaxPrincipal`, `TokenVersionService`), `config/` (typed `*Properties` records + `@Configuration`
beans), `dto/request|response/...`, `exception/` (`AuthmaxException` base + `GlobalExceptionHandler`
`@RestControllerAdvice` producing a uniform `ApiResponse` / `ErrorResponse` envelope).

### Database

16 tables managed by **Flyway** (`src/main/resources/db/migration/V1..V6`). `ddl-auto=validate` —
**schema changes must be new `V*__*.sql` migrations**, never entity-only edits. Tables: `users`,
`tenants`, `user_tenants` (M:N + role + per-user 2FA), `refresh_tokens`, `api_keys`, `oauth_providers`,
`oauth_connections`, `email_verification_tokens`, `password_reset_tokens`, `two_factor_tokens`
(carry a `challenge_id`), `login_attempts`, `outbox_events`, `audit_logs`, plus the corporate-auth
tables `tenant_email_domains`, `tenant_cookie_origins`, `tenant_invitations` (V5). Refresh tokens are
DB-stored and revocable/one-time (each `/refresh` rotates the pair). V6 adds `avatar_key`,
`avatar_content_type`, `avatar_updated_at` to `users`, and the `allow_avatars` flag to `tenants`.

## Configuration

All config is env-driven through `application.properties` (`${VAR:default}` placeholders); see
`env.example` for the full list. Three-level precedence for tenant features:
**tenant DB column (nullable) > global `APP_FEATURE_*` env > hardcoded default**. Notable groups:
`app.jwt.*`, `app.feature.*`, `app.email.*` + `app.outbox.*`, `app.security.*` (CORS, public/bootstrap
paths, bcrypt cost, token-version cache), `app.api-key.*`, `app.token.*` (token byte lengths, 2FA code
digits/TTL), `app.admin.*` (tenant-bootstrap `X-Admin-Key`), `app.superadmin.*`, `app.oauth.*`,
`app.avatar.*` (S3 storage, crop, access mode — see *Profile avatars* above).

## Conventions

- **Lombok** is used throughout; ensure annotation processing is on. Config classes favor typed
  `@ConfigurationProperties` records (`JwtConfig`, `SecurityProperties`, `OutboxConfig`, etc.).
- Controllers return the `ApiResponse<T>` success envelope; errors flow through `GlobalExceptionHandler`
  — throw a subclass of `AuthmaxException` (it carries the error code + HTTP status) rather than
  building error responses by hand.
- All data access is tenant-scoped — when adding queries, filter by tenant and read the current tenant
  from `TenantContext`, don't trust caller-supplied IDs.