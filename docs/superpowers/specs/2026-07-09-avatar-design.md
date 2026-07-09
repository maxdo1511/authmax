# Profile Avatar Feature — Design

**Date:** 2026-07-09
**Status:** Approved (design), pending implementation plan

## Summary

Add a profile icon (avatar) to authmax. Each user has **one global avatar** shown across
every tenant/service they log into. Icons are stored in **Yandex Object Storage** (S3-compatible)
and normalized to a configurable square size (default 512×512, center-cropped) on upload. The
feature is gated **per tenant** via a flag, and all processing constraints are **config-driven and
independently disable-able** — only the max file size is always enforced.

Two capabilities are delivered:
1. An **admin API** to enable/disable the feature per tenant (extends the existing tenant-update endpoint).
2. A **CRUD API** for the user's own avatar (upload/replace, get, delete).

The avatar URL propagates automatically to every client service through the `/api/v1/user/profile`
and `/api/v1/validate` responses.

## Decisions (from brainstorming)

- **Scope:** one global avatar per user (users are shared across tenants; the icon is shown identically everywhere). The per-tenant flag only gates whether a tenant exposes upload/display.
- **S3 access mode:** selectable via **global authmax config** — `PUBLIC` (stable public URL) or `PRESIGNED` (time-limited signed GET URLs). Both supported.
- **Processing:** center-crop the largest centered square → scale to the configured size → encode to a configured output format. Crop, format allow-list, and target size are all configurable; crop can be turned off entirely (store original bytes). Max file size is the one always-on limit.
- **S3 client:** AWS SDK for Java v2 (`S3Client` / `S3Presigner`) pointed at `storage.yandexcloud.net`.
- **Image library:** Thumbnailator.
- **Validate propagation:** `/api/v1/validate` does a targeted user lookup to derive the current avatar URL (not a JWT claim), so avatar changes/removals take effect immediately.

## Data Model

New nullable columns on `users` (avatar is global, so it lives on the user, not on `user_tenants`):

| Column | Type | Purpose |
|---|---|---|
| `avatar_key` | TEXT, nullable | S3 object key including its real extension (e.g. `avatars/{user_uid}.png`). Null = no avatar. |
| `avatar_content_type` | VARCHAR(100), nullable | Stored content-type; needed because when crop/normalization is disabled the format is whatever was uploaded. Used to set correct Content-Type and build responses. |
| `avatar_updated_at` | TIMESTAMP, nullable | Cache-busting `?v=` query param on the derived URL. |

Per-tenant feature flag on `tenants` (follows the existing three-level precedence pattern
**tenant column > global env > default**, like `require_2fa`):

| Column | Type | Purpose |
|---|---|---|
| `allow_avatars` | BOOLEAN, nullable | Per-tenant override. Null = fall back to global default. |

Schema ships as a new Flyway migration **`V6__avatars.sql`** (never entity-only — `ddl-auto=validate`).

## Configuration

New typed `@ConfigurationProperties("app.avatar")` record `AvatarProperties` (matches
`JwtConfig`/`SecurityProperties` pattern). All values env-driven via `${VAR:default}`; documented in `env.example`.

```
app.avatar.enabled=false                        # global master switch
app.avatar.s3.access-mode=PUBLIC                # PUBLIC | PRESIGNED
app.avatar.s3.endpoint=https://storage.yandexcloud.net
app.avatar.s3.bucket=
app.avatar.s3.region=ru-central1
app.avatar.s3.access-key=
app.avatar.s3.secret-key=
app.avatar.s3.public-base-url=                  # optional CDN/custom domain for PUBLIC mode
app.avatar.s3.presign-ttl-seconds=3600          # PRESIGNED mode only
app.avatar.max-file-size-bytes=5242880          # ALWAYS enforced (cannot be disabled)
app.avatar.allowed-formats=png,jpeg,webp        # blank/empty = accept any format
app.avatar.crop.enabled=true                    # false = store original bytes, no resize/crop
app.avatar.crop.width=512
app.avatar.crop.height=512
app.avatar.crop.output-format=png               # format avatars are normalized to when crop.enabled
```

**Constraint rules:**
- `max-file-size-bytes` is the only always-on check.
- `allowed-formats` empty → accept any format (real content-type sniffed, extension not trusted).
- `crop.enabled=false` → original bytes and format preserved as-is.

**Feature-enabled resolution** for a given tenant: `tenants.allow_avatars` (if non-null) →
else global `app.avatar.enabled`. A false result at either level (or a global master `enabled=false`)
disables upload/delete for that tenant's users.

## API

### Admin — enable/disable per tenant

Extends the existing `PUT /api/v1/admin/tenant/{tenantKey}` (no new endpoint):
- Add `allowAvatars` (Boolean, nullable) to the tenant update request DTO.
- Add `allowAvatars` to `TenantResponse`.
- Also surfaced in the super-admin dashboard tenant view.

### User — avatar CRUD

New `AvatarController` at `/api/v1/user/avatar`, guarded by the same
`@PreAuthorize("hasRole('USER') or hasRole('TENANT_ADMIN') or hasRole('ADMIN')")` as `UserController`.
Each mutating call first checks the **current tenant has avatars enabled**.

| Method | Path | Body | Purpose |
|---|---|---|---|
| `POST` | `/api/v1/user/avatar` | multipart `file` | Upload/replace. Validate → process → put to S3 → persist columns. Returns `AvatarResponse{url, updatedAt}`. |
| `GET` | `/api/v1/user/avatar` | — | Return current `AvatarResponse` (or success with null url when none). |
| `DELETE` | `/api/v1/user/avatar` | — | Delete S3 object and null the columns. |

Controllers return the `ApiResponse<T>` envelope; errors flow through `GlobalExceptionHandler`.

## Service Layer (`service/avatar/`)

- **`AvatarStorageService`** — S3 port over AWS SDK v2. Responsibilities: `put(key, bytes, contentType)`,
  `delete(key)`, and `deriveUrl(key, contentType, updatedAt)`.
  - PUBLIC mode: `{public-base-url or endpoint/bucket}/{key}?v={updatedAtEpoch}`.
  - PRESIGNED mode: `S3Presigner` GET URL with `presign-ttl-seconds`.
- **`AvatarImageProcessor`** — Thumbnailator. When `crop.enabled`: center-crop largest square →
  scale to `crop.width×height` → encode to `crop.output-format`, returning bytes + content-type.
  When disabled: pass original bytes/content-type through.
- **`AvatarService`** — orchestrates in one transaction: enforce `max-file-size` (always) → optional
  format allow-list check (sniff real content-type, don't trust the filename) → process →
  `AvatarStorageService.put` → persist `avatar_key` / `avatar_content_type` / `avatar_updated_at`.
  Delete path removes the object then nulls the columns.

New exceptions (subclasses of `AuthmaxException`, carrying code + HTTP status):
`AvatarDisabledException` (403), `AvatarTooLargeException` (413),
`UnsupportedAvatarFormatException` (415), `AvatarStorageException` (502).

## Propagation to Client Services

The avatar URL is derived at read-time (never stored as a full URL) and added to the two responses
services already consume:

- **`ProfileResponse`** (`GET /api/v1/user/profile`) — new `avatarUrl` field.
- **`ValidateTokenResponse`** (`POST /api/v1/validate`) — new `avatarUrl` field,
  `@JsonInclude(NON_NULL)` so it is absent when the user has no avatar or the caller tenant has
  avatars disabled.

`ValidationController` currently builds its response purely from JWT claims. To include the avatar URL
it will perform a **targeted user lookup by the token subject** (the endpoint already touches
`TokenVersionService`). Rationale: avatars change independently of tokens; a JWT claim would go stale
and could show a removed icon until token expiry. The lookup is keyed by the user UID (indexed).

Integration guidance documented in `INTEGRATION.md` (Russian, per project convention): any service
that validates a token automatically receives the icon URL with no extra call.

## Error Handling

- Upload/delete S3 failures → `AvatarStorageException` (502) via `GlobalExceptionHandler`.
- Read-time URL derivation in PUBLIC mode is pure string-building and cannot fail.
- PRESIGNED derivation failure logs a warning and **omits** the URL rather than breaking
  profile/validate responses.
- Feature disabled for the tenant → `AvatarDisabledException` (403) on mutating calls.

## Testing

- **Unit — `AvatarImageProcessor`:** center-crop math (portrait/landscape/square inputs),
  scale-to-target, output-format normalization, and crop-disabled passthrough — using real sample images.
- **Unit — `AvatarService`:** validation gates (over-size rejected, disallowed format rejected,
  feature-flag-off rejected) with a mocked `AvatarStorageService` port.
- **Integration (`*IntegrationTest`, Testcontainers Postgres):** upload → profile shows url →
  validate shows url → delete; plus feature-flag-off returns 403. S3 is mocked at the
  `AvatarStorageService` port, so tests need no live bucket.

## Dependencies (pom.xml)

- `software.amazon.awssdk:s3` (v2) — S3-compatible client + presigner.
- `net.coobird:thumbnailator` — image crop/scale.

## Out of Scope (YAGNI)

- Per-tenant avatars / multiple avatars per user.
- Avatar moderation, EXIF stripping beyond what re-encoding already does, animated formats.
- CDN provisioning (only an optional `public-base-url` hook is provided).
