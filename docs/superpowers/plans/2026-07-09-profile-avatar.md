# Profile Avatar Feature Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give each user one global profile icon, stored in Yandex Object Storage (S3), auto-cropped to a configurable square, gated per tenant, with CRUD + admin-enable APIs, and surface its URL to every client service.

**Architecture:** A new `service/avatar/` package holds three focused units — an S3 storage port (`AvatarStorageService` / `S3AvatarStorageService`), an image processor (`AvatarImageProcessor`, Thumbnailator), and an orchestrating `AvatarService`. A new `AvatarController` exposes user CRUD; the existing tenant-update endpoint gains an `allowAvatars` flag. The avatar URL is derived at read-time from a stored S3 key and injected into `ProfileResponse` and `ValidateTokenResponse`.

**Tech Stack:** Spring Boot 3.5.5, Java 21, AWS SDK for Java v2 (`s3`), Thumbnailator, Flyway, JPA, Lombok, Testcontainers/JUnit 5.

## Global Constraints

- Java 21, Spring Boot 3.5.5. Lombok everywhere; annotation processing on.
- `ddl-auto=validate` — every schema change is a NEW `V*__*.sql` Flyway migration, never an entity-only edit.
- Config is env-driven via `${VAR:default}` in `application.properties`; typed `@ConfigurationProperties` beans, documented in `env.example`.
- Controllers return `ApiResponse<T>`; errors are thrown as `AuthmaxException` subclasses and handled by `GlobalExceptionHandler`. Never build error bodies by hand.
- All data access is tenant-scoped; read the current tenant from `TenantContext`, never trust caller-supplied IDs.
- Package root: `ru.hbb.authmax`.
- Max-file-size is the ONLY always-on upload check. Format allow-list and crop are independently disable-able via config.
- Default `app.avatar.allowed-formats=png,jpeg` (webp/gif decode requires an extra ImageIO plugin; documented, not enabled).

---

### Task 1: Dependencies + `AvatarProperties` config

**Files:**
- Modify: `pom.xml` (add two dependencies)
- Create: `src/main/java/ru/hbb/authmax/config/AvatarProperties.java`
- Test: `src/test/java/ru/hbb/authmax/config/AvatarPropertiesTest.java`

**Interfaces:**
- Produces: `AvatarProperties` bean, prefix `app.avatar`, with nested `S3` and `Crop`. Accessors used later: `isEnabled()`, `getMaxFileSizeBytes()` (long), `getAllowedFormats()` (`List<String>`), `getS3()`, `getCrop()`; `S3.getAccessMode()` (`AccessMode` enum `PUBLIC|PRESIGNED`), `getEndpoint()`, `getBucket()`, `getRegion()`, `getAccessKey()`, `getSecretKey()`, `getPublicBaseUrl()`, `getPresignTtlSeconds()` (long); `Crop.isEnabled()`, `getWidth()` (int), `getHeight()` (int), `getOutputFormat()` (String).

- [ ] **Step 1: Add dependencies to `pom.xml`**

Insert inside `<dependencies>` (after the flyway entries):

```xml
		<dependency>
			<groupId>software.amazon.awssdk</groupId>
			<artifactId>s3</artifactId>
			<version>2.29.20</version>
		</dependency>
		<dependency>
			<groupId>net.coobird</groupId>
			<artifactId>thumbnailator</artifactId>
			<version>0.4.20</version>
		</dependency>
```

- [ ] **Step 2: Write the failing test**

```java
package ru.hbb.authmax.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarPropertiesTest {

    @Test
    void defaultsAreSafeAndDisabled() {
        AvatarProperties p = new AvatarProperties();
        assertThat(p.isEnabled()).isFalse();
        assertThat(p.getMaxFileSizeBytes()).isEqualTo(5_242_880L);
        assertThat(p.getAllowedFormats()).containsExactly("png", "jpeg");
        assertThat(p.getS3().getAccessMode()).isEqualTo(AvatarProperties.AccessMode.PUBLIC);
        assertThat(p.getS3().getEndpoint()).isEqualTo("https://storage.yandexcloud.net");
        assertThat(p.getS3().getRegion()).isEqualTo("ru-central1");
        assertThat(p.getS3().getPresignTtlSeconds()).isEqualTo(3600L);
        assertThat(p.getCrop().isEnabled()).isTrue();
        assertThat(p.getCrop().getWidth()).isEqualTo(512);
        assertThat(p.getCrop().getHeight()).isEqualTo(512);
        assertThat(p.getCrop().getOutputFormat()).isEqualTo("png");
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./mvnw test -Dtest=AvatarPropertiesTest`
Expected: FAIL — `AvatarProperties` does not exist / compilation error.

- [ ] **Step 4: Write `AvatarProperties`**

```java
package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuration for the profile-avatar feature (prefix {@code app.avatar}).
 * Global master switch, S3 storage settings, and image-processing rules. Only
 * {@code maxFileSizeBytes} is always enforced; the format allow-list and crop are
 * each independently disable-able.
 */
@Configuration
@ConfigurationProperties(prefix = "app.avatar")
@Data
public class AvatarProperties {

    public enum AccessMode { PUBLIC, PRESIGNED }

    /** Global master switch. Per-tenant {@code allow_avatars} can still gate individual tenants. */
    private boolean enabled = false;

    /** Always enforced. The one limit that cannot be turned off. */
    private long maxFileSizeBytes = 5_242_880L;

    /** Accepted input formats (lower-case, no dot). Empty list = accept any format. */
    private List<String> allowedFormats = List.of("png", "jpeg");

    private S3 s3 = new S3();
    private Crop crop = new Crop();

    @Data
    public static class S3 {
        private AccessMode accessMode = AccessMode.PUBLIC;
        private String endpoint = "https://storage.yandexcloud.net";
        private String bucket = "";
        private String region = "ru-central1";
        private String accessKey = "";
        private String secretKey = "";
        /** Optional CDN / custom domain for PUBLIC mode. Blank = derive from endpoint + bucket. */
        private String publicBaseUrl = "";
        /** PRESIGNED mode only. */
        private long presignTtlSeconds = 3600L;
    }

    @Data
    public static class Crop {
        /** false = store original bytes/format, no resize or crop. */
        private boolean enabled = true;
        private int width = 512;
        private int height = 512;
        /** Format all avatars are normalized to when crop is enabled. */
        private String outputFormat = "png";
    }
}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `./mvnw test -Dtest=AvatarPropertiesTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add pom.xml src/main/java/ru/hbb/authmax/config/AvatarProperties.java src/test/java/ru/hbb/authmax/config/AvatarPropertiesTest.java
git commit -m "feat(avatar): add S3/Thumbnailator deps and AvatarProperties config"
```

---

### Task 2: Schema migration + entity columns

**Files:**
- Create: `src/main/resources/db/migration/V6__avatars.sql`
- Modify: `src/main/java/ru/hbb/authmax/entity/User.java` (add 3 columns)
- Modify: `src/main/java/ru/hbb/authmax/entity/Tenant.java` (add 1 column)
- Test: `src/test/java/ru/hbb/authmax/repository/AvatarColumnsRepositoryTest.java`

**Interfaces:**
- Produces: `User.getAvatarKey()/setAvatarKey(String)`, `getAvatarContentType()/setAvatarContentType(String)`, `getAvatarUpdatedAt()/setAvatarUpdatedAt(LocalDateTime)`; `Tenant.getAllowAvatars()/setAllowAvatars(Boolean)` (nullable — null means "fall back to global default").

- [ ] **Step 1: Write the migration**

```sql
-- V6: profile avatars (global per-user icon + per-tenant feature flag)

ALTER TABLE users
    ADD COLUMN avatar_key           TEXT,
    ADD COLUMN avatar_content_type  VARCHAR(100),
    ADD COLUMN avatar_updated_at    TIMESTAMP;

ALTER TABLE tenants
    ADD COLUMN allow_avatars        BOOLEAN;
```

- [ ] **Step 2: Add columns to `User.java`**

Insert after the `tokenVersion` field (before `onCreate()`):

```java
    /** S3 object key of this user's avatar (global across tenants). Null = no avatar. */
    @Column(name = "avatar_key", columnDefinition = "TEXT")
    private String avatarKey;

    /** Stored content-type of the avatar object; used to serve/build the correct URL. */
    @Column(name = "avatar_content_type", length = 100)
    private String avatarContentType;

    /** When the avatar was last changed; used as a cache-busting query param on the URL. */
    @Column(name = "avatar_updated_at")
    private LocalDateTime avatarUpdatedAt;
```

- [ ] **Step 3: Add column to `Tenant.java`**

Insert after the `autoJoinByDomain` field:

```java
    /**
     * Per-tenant override for the avatar feature. Null = fall back to the global
     * {@code app.avatar.enabled} default (three-level precedence, like {@link #require2fa}).
     */
    @Column(name = "allow_avatars")
    private Boolean allowAvatars;
```

- [ ] **Step 4: Write the failing test**

```java
package ru.hbb.authmax.repository;

import org.junit.jupiter.api.Test;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarColumnsRepositoryTest extends BaseIntegrationTest {

    @Test
    void persistsUserAvatarColumns() {
        User u = User.builder()
                .uid(UUID.randomUUID())
                .email("avatar-user@example.com")
                .avatarKey("avatars/abc.png")
                .avatarContentType("image/png")
                .avatarUpdatedAt(LocalDateTime.now())
                .build();
        User saved = userRepository.saveAndFlush(u);

        User loaded = userRepository.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getAvatarKey()).isEqualTo("avatars/abc.png");
        assertThat(loaded.getAvatarContentType()).isEqualTo("image/png");
        assertThat(loaded.getAvatarUpdatedAt()).isNotNull();
    }

    @Test
    void tenantAllowAvatarsDefaultsToNull() {
        Tenant t = tenantRepository.findByTenantKey("default").orElseThrow();
        assertThat(t.getAllowAvatars()).isNull();
    }
}
```

Note: `TenantRepository.findByTenantKey` already exists (used across the codebase). If your IDE flags it, confirm via `grep -n findByTenantKey src/main/java/ru/hbb/authmax/repository/TenantRepository.java`.

- [ ] **Step 5: Run test to verify it passes** (migration + entity together make it pass; Flyway `validate` also proves the schema matches)

Run: `./mvnw test -Dtest=AvatarColumnsRepositoryTest` (requires Docker)
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/main/resources/db/migration/V6__avatars.sql src/main/java/ru/hbb/authmax/entity/User.java src/main/java/ru/hbb/authmax/entity/Tenant.java src/test/java/ru/hbb/authmax/repository/AvatarColumnsRepositoryTest.java
git commit -m "feat(avatar): V6 migration and avatar/allow_avatars columns"
```

---

### Task 3: `AvatarImageProcessor` (center-crop + format sniff)

**Files:**
- Create: `src/main/java/ru/hbb/authmax/service/avatar/AvatarImageProcessor.java`
- Create: `src/main/java/ru/hbb/authmax/service/avatar/ProcessedImage.java`
- Test: `src/test/java/ru/hbb/authmax/service/avatar/AvatarImageProcessorTest.java`

**Interfaces:**
- Consumes: `AvatarProperties` (Task 1).
- Produces:
  - `record ProcessedImage(byte[] bytes, String contentType, String extension)`.
  - `AvatarImageProcessor.process(byte[] input) -> ProcessedImage` — center-crops the largest square and scales to `crop.width×height` in `crop.output-format` when crop enabled; otherwise returns input unchanged with its sniffed content-type/extension. Throws `IllegalArgumentException` if the bytes are not a decodable image (caller maps this to a 415).
  - `AvatarImageProcessor.sniff(byte[] input) -> String` — returns detected format token (`png`/`jpeg`/`gif`/`webp`) or `null` if unknown.

- [ ] **Step 1: Write `ProcessedImage`**

```java
package ru.hbb.authmax.service.avatar;

/** Result of avatar processing: the final bytes plus their content-type and file extension. */
public record ProcessedImage(byte[] bytes, String contentType, String extension) {}
```

- [ ] **Step 2: Write the failing test**

```java
package ru.hbb.authmax.service.avatar;

import org.junit.jupiter.api.Test;
import ru.hbb.authmax.config.AvatarProperties;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvatarImageProcessorTest {

    private final AvatarImageProcessor processor = new AvatarImageProcessor(new AvatarProperties());

    private byte[] png(int w, int h) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, w, h);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    @Test
    void cropsLandscapeToSquare512Png() throws IOException {
        ProcessedImage result = processor.process(png(1000, 400));
        BufferedImage decoded = ImageIO.read(new java.io.ByteArrayInputStream(result.bytes()));
        assertThat(decoded.getWidth()).isEqualTo(512);
        assertThat(decoded.getHeight()).isEqualTo(512);
        assertThat(result.contentType()).isEqualTo("image/png");
        assertThat(result.extension()).isEqualTo("png");
    }

    @Test
    void passesThroughWhenCropDisabled() throws IOException {
        AvatarProperties props = new AvatarProperties();
        props.getCrop().setEnabled(false);
        AvatarImageProcessor passthrough = new AvatarImageProcessor(props);
        byte[] original = png(300, 700);

        ProcessedImage result = passthrough.process(original);

        assertThat(result.bytes()).isEqualTo(original);
        assertThat(result.contentType()).isEqualTo("image/png");
        assertThat(result.extension()).isEqualTo("png");
    }

    @Test
    void rejectsNonImageBytes() {
        assertThatThrownBy(() -> processor.process("not an image".getBytes()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./mvnw test -Dtest=AvatarImageProcessorTest`
Expected: FAIL — `AvatarImageProcessor` does not exist.

- [ ] **Step 4: Write `AvatarImageProcessor`**

```java
package ru.hbb.authmax.service.avatar;

import lombok.RequiredArgsConstructor;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Component;
import ru.hbb.authmax.config.AvatarProperties;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Turns an arbitrary uploaded image into the stored avatar. When crop is enabled: takes the
 * largest centered square and scales it to the configured size in the configured format.
 * When disabled: returns the original bytes untouched (format sniffed from the header).
 */
@Component
@RequiredArgsConstructor
public class AvatarImageProcessor {

    private final AvatarProperties properties;

    public ProcessedImage process(byte[] input) {
        String format = sniff(input);
        if (!properties.getCrop().isEnabled()) {
            if (format == null) {
                throw new IllegalArgumentException("Unrecognized image format");
            }
            return new ProcessedImage(input, contentTypeFor(format), format);
        }

        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(input));
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read image", e);
        }
        if (image == null) {
            throw new IllegalArgumentException("Unrecognized or undecodable image");
        }

        BufferedImage square = centerSquare(image);
        String outFormat = properties.getCrop().getOutputFormat().toLowerCase();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Thumbnails.of(square)
                    .size(properties.getCrop().getWidth(), properties.getCrop().getHeight())
                    .outputFormat(outFormat)
                    .toOutputStream(out);
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to process image", e);
        }
        return new ProcessedImage(out.toByteArray(), contentTypeFor(outFormat), outFormat);
    }

    private BufferedImage centerSquare(BufferedImage image) {
        int side = Math.min(image.getWidth(), image.getHeight());
        int x = (image.getWidth() - side) / 2;
        int y = (image.getHeight() - side) / 2;
        return image.getSubimage(x, y, side, side);
    }

    /** Detect format from magic bytes. Returns {@code png|jpeg|gif|webp} or null. */
    public String sniff(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpeg";
        }
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') {
            return "gif";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private String contentTypeFor(String format) {
        return "image/" + ("jpg".equals(format) ? "jpeg" : format);
    }
}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `./mvnw test -Dtest=AvatarImageProcessorTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/ru/hbb/authmax/service/avatar/ProcessedImage.java src/main/java/ru/hbb/authmax/service/avatar/AvatarImageProcessor.java src/test/java/ru/hbb/authmax/service/avatar/AvatarImageProcessorTest.java
git commit -m "feat(avatar): AvatarImageProcessor center-crop + format sniffing"
```

---

### Task 4: Avatar exceptions

**Files:**
- Create: `src/main/java/ru/hbb/authmax/exception/AvatarDisabledException.java`
- Create: `src/main/java/ru/hbb/authmax/exception/AvatarTooLargeException.java`
- Create: `src/main/java/ru/hbb/authmax/exception/UnsupportedAvatarFormatException.java`
- Create: `src/main/java/ru/hbb/authmax/exception/AvatarStorageException.java`
- Test: `src/test/java/ru/hbb/authmax/exception/AvatarExceptionsTest.java`

**Interfaces:**
- Produces: four `AuthmaxException` subclasses with fixed codes/statuses:
  - `AvatarDisabledException(String)` → code `AVATAR_DISABLED`, HTTP 403.
  - `AvatarTooLargeException(String)` → code `AVATAR_TOO_LARGE`, HTTP 413.
  - `UnsupportedAvatarFormatException(String)` → code `AVATAR_FORMAT_UNSUPPORTED`, HTTP 415.
  - `AvatarStorageException(String, Throwable)` → code `AVATAR_STORAGE_ERROR`, HTTP 502.

- [ ] **Step 1: Write the failing test**

```java
package ru.hbb.authmax.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarExceptionsTest {

    @Test
    void carryExpectedCodesAndStatuses() {
        assertThat(new AvatarDisabledException("x").getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(new AvatarDisabledException("x").getCode()).isEqualTo("AVATAR_DISABLED");
        assertThat(new AvatarTooLargeException("x").getHttpStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(new UnsupportedAvatarFormatException("x").getHttpStatus())
                .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(new AvatarStorageException("x", new RuntimeException()).getHttpStatus())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./mvnw test -Dtest=AvatarExceptionsTest`
Expected: FAIL — classes do not exist.

- [ ] **Step 3: Write the four exception classes**

`AvatarDisabledException.java`:
```java
package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** Avatar feature is disabled for the current tenant. */
public class AvatarDisabledException extends AuthmaxException {
    public AvatarDisabledException(String message) {
        super(message, "AVATAR_DISABLED", HttpStatus.FORBIDDEN);
    }
}
```

`AvatarTooLargeException.java`:
```java
package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** Uploaded avatar exceeds the configured max file size. */
public class AvatarTooLargeException extends AuthmaxException {
    public AvatarTooLargeException(String message) {
        super(message, "AVATAR_TOO_LARGE", HttpStatus.PAYLOAD_TOO_LARGE);
    }
}
```

`UnsupportedAvatarFormatException.java`:
```java
package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** Uploaded avatar is not a recognized/allowed image format. */
public class UnsupportedAvatarFormatException extends AuthmaxException {
    public UnsupportedAvatarFormatException(String message) {
        super(message, "AVATAR_FORMAT_UNSUPPORTED", HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }
}
```

`AvatarStorageException.java`:
```java
package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** S3 storage operation (put/delete) failed. */
public class AvatarStorageException extends AuthmaxException {
    public AvatarStorageException(String message, Throwable cause) {
        super(message, "AVATAR_STORAGE_ERROR", HttpStatus.BAD_GATEWAY, cause);
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./mvnw test -Dtest=AvatarExceptionsTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/ru/hbb/authmax/exception/Avatar*.java src/main/java/ru/hbb/authmax/exception/UnsupportedAvatarFormatException.java src/test/java/ru/hbb/authmax/exception/AvatarExceptionsTest.java
git commit -m "feat(avatar): storage/validation exception types"
```

---

### Task 5: `AvatarStorageService` port + S3 impl + client beans

**Files:**
- Create: `src/main/java/ru/hbb/authmax/service/avatar/AvatarStorageService.java` (interface)
- Create: `src/main/java/ru/hbb/authmax/service/avatar/S3AvatarStorageService.java`
- Create: `src/main/java/ru/hbb/authmax/config/AvatarS3Config.java`
- Test: `src/test/java/ru/hbb/authmax/service/avatar/S3AvatarStorageServiceUrlTest.java`

**Interfaces:**
- Consumes: `AvatarProperties` (Task 1), `AvatarStorageException` (Task 4).
- Produces interface `AvatarStorageService`:
  - `void put(String key, byte[] bytes, String contentType)`
  - `void delete(String key)`
  - `String url(String key, String contentType, java.time.LocalDateTime updatedAt)` — PUBLIC: stable URL with cache-busting `?v=`; PRESIGNED: signed GET URL.
- `AvatarS3Config` exposes `S3Client` and `S3Presigner` beans (only when `app.avatar.enabled=true`), so tests that don't enable avatars need no AWS credentials.

- [ ] **Step 1: Write the interface**

```java
package ru.hbb.authmax.service.avatar;

import java.time.LocalDateTime;

/** Storage port for avatar objects. Backed by S3 in production, mocked in tests. */
public interface AvatarStorageService {

    void put(String key, byte[] bytes, String contentType);

    void delete(String key);

    /** Derive a browser-usable URL for the stored object per the configured access mode. */
    String url(String key, String contentType, LocalDateTime updatedAt);
}
```

- [ ] **Step 2: Write the failing test (PUBLIC-mode URL building — no AWS calls)**

```java
package ru.hbb.authmax.service.avatar;

import org.junit.jupiter.api.Test;
import ru.hbb.authmax.config.AvatarProperties;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class S3AvatarStorageServiceUrlTest {

    private S3AvatarStorageService service(AvatarProperties props) {
        // S3Client/S3Presigner are only needed by put/delete/presign; null is safe for PUBLIC url().
        return new S3AvatarStorageService(props, null, null);
    }

    @Test
    void publicUrlFromEndpointAndBucketWithCacheBust() {
        AvatarProperties props = new AvatarProperties();
        props.getS3().setBucket("am-avatars");
        LocalDateTime t = LocalDateTime.of(2026, 7, 9, 12, 0, 0);

        String url = service(props).url("avatars/abc.png", "image/png", t);

        assertThat(url).startsWith("https://storage.yandexcloud.net/am-avatars/avatars/abc.png?v=");
    }

    @Test
    void publicUrlPrefersPublicBaseUrl() {
        AvatarProperties props = new AvatarProperties();
        props.getS3().setBucket("am-avatars");
        props.getS3().setPublicBaseUrl("https://cdn.example.com");
        LocalDateTime t = LocalDateTime.of(2026, 7, 9, 12, 0, 0);

        String url = service(props).url("avatars/abc.png", "image/png", t);

        assertThat(url).startsWith("https://cdn.example.com/avatars/abc.png?v=");
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./mvnw test -Dtest=S3AvatarStorageServiceUrlTest`
Expected: FAIL — `S3AvatarStorageService` does not exist.

- [ ] **Step 4: Write `S3AvatarStorageService`**

```java
package ru.hbb.authmax.service.avatar;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.hbb.authmax.config.AvatarProperties;
import ru.hbb.authmax.exception.AvatarStorageException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * S3 (Yandex Object Storage) implementation of the avatar storage port.
 * PUBLIC mode returns a stable object URL (bucket must be public-read); PRESIGNED mode
 * returns a time-limited signed GET URL.
 */
@Service
@Slf4j
public class S3AvatarStorageService implements AvatarStorageService {

    private final AvatarProperties properties;
    private final S3Client s3Client;
    private final S3Presigner presigner;

    public S3AvatarStorageService(AvatarProperties properties, S3Client s3Client, S3Presigner presigner) {
        this.properties = properties;
        this.s3Client = s3Client;
        this.presigner = presigner;
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(properties.getS3().getBucket())
                            .key(key)
                            .contentType(contentType)
                            .build(),
                    RequestBody.fromBytes(bytes));
        } catch (RuntimeException e) {
            throw new AvatarStorageException("Failed to upload avatar to storage", e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(properties.getS3().getBucket())
                    .key(key)
                    .build());
        } catch (RuntimeException e) {
            throw new AvatarStorageException("Failed to delete avatar from storage", e);
        }
    }

    @Override
    public String url(String key, String contentType, LocalDateTime updatedAt) {
        if (properties.getS3().getAccessMode() == AvatarProperties.AccessMode.PRESIGNED) {
            return presignedUrl(key);
        }
        return publicUrl(key, updatedAt);
    }

    private String publicUrl(String key, LocalDateTime updatedAt) {
        String base = properties.getS3().getPublicBaseUrl();
        if (base == null || base.isBlank()) {
            base = properties.getS3().getEndpoint() + "/" + properties.getS3().getBucket();
        }
        base = base.replaceAll("/+$", "");
        long version = updatedAt == null ? 0L : updatedAt.toEpochSecond(ZoneOffset.UTC);
        return base + "/" + key + "?v=" + version;
    }

    private String presignedUrl(String key) {
        try {
            GetObjectPresignRequest presign = GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofSeconds(properties.getS3().getPresignTtlSeconds()))
                    .getObjectRequest(b -> b.bucket(properties.getS3().getBucket()).key(key))
                    .build();
            return presigner.presignGetObject(presign).url().toString();
        } catch (RuntimeException e) {
            // Read-time failures must not break profile/validate — omit the URL instead.
            log.warn("Failed to presign avatar URL for key {}: {}", key, e.getMessage());
            return null;
        }
    }
}
```

- [ ] **Step 5: Write `AvatarS3Config` (client beans, only when enabled)**

```java
package ru.hbb.authmax.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/**
 * S3 client/presigner beans for the avatar feature, wired to Yandex Object Storage.
 * Created only when {@code app.avatar.enabled=true}, so environments (and most tests)
 * that leave the feature off need no AWS credentials.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.avatar", name = "enabled", havingValue = "true")
public class AvatarS3Config {

    @Bean
    public S3Client avatarS3Client(AvatarProperties props) {
        return S3Client.builder()
                .endpointOverride(URI.create(props.getS3().getEndpoint()))
                .region(Region.of(props.getS3().getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.getS3().getAccessKey(), props.getS3().getSecretKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Bean
    public S3Presigner avatarS3Presigner(AvatarProperties props) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(props.getS3().getEndpoint()))
                .region(Region.of(props.getS3().getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.getS3().getAccessKey(), props.getS3().getSecretKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }
}
```

Note: because the S3 beans are conditional, `S3AvatarStorageService` receives `null` for `S3Client`/`S3Presigner` when the feature is disabled. That is safe — `put`/`delete` are only reached after the feature-enabled check in `AvatarService` (Task 6), and PUBLIC-mode `url()` never touches them. Constructor injection of possibly-null beans works because Spring resolves them as optional only if present; to be explicit, annotate the constructor params. Adjust the constructor:

```java
    public S3AvatarStorageService(AvatarProperties properties,
                                  @org.springframework.beans.factory.annotation.Autowired(required = false) S3Client s3Client,
                                  @org.springframework.beans.factory.annotation.Autowired(required = false) S3Presigner presigner) {
        this.properties = properties;
        this.s3Client = s3Client;
        this.presigner = presigner;
    }
```

- [ ] **Step 6: Run test to verify it passes**

Run: `./mvnw test -Dtest=S3AvatarStorageServiceUrlTest`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add src/main/java/ru/hbb/authmax/service/avatar/AvatarStorageService.java src/main/java/ru/hbb/authmax/service/avatar/S3AvatarStorageService.java src/main/java/ru/hbb/authmax/config/AvatarS3Config.java src/test/java/ru/hbb/authmax/service/avatar/S3AvatarStorageServiceUrlTest.java
git commit -m "feat(avatar): S3 storage port, impl, and conditional client beans"
```

---

### Task 6: `AvatarService` orchestration + feature resolution

**Files:**
- Create: `src/main/java/ru/hbb/authmax/service/avatar/AvatarService.java`
- Test: `src/test/java/ru/hbb/authmax/service/avatar/AvatarServiceTest.java`

**Interfaces:**
- Consumes: `AvatarProperties`, `AvatarImageProcessor`, `AvatarStorageService`, `UserRepository` (`findActiveByUid`, `save`), `TenantRepository` (`findByTenantKey`), `AvatarProperties`, avatar exceptions.
- Produces:
  - `boolean enabledFor(Tenant tenant)` — `tenant.getAllowAvatars()` if non-null, else `properties.isEnabled()`.
  - `record AvatarView(String url, LocalDateTime updatedAt)`.
  - `AvatarView upload(String tenantKey, String userUid, byte[] bytes, long declaredSize)` — enforces feature-enabled → max-size → format allow-list → process → store → persist. Returns the new view.
  - `AvatarView current(String tenantKey, String userUid)` — returns view (url null if no avatar or tenant disabled).
  - `void delete(String tenantKey, String userUid)` — feature-enabled → delete object (if any) → null columns.
  - `String urlForUser(User user)` — read-time URL or null (used by profile/validate); returns null when `avatarKey` is null.

- [ ] **Step 1: Write the failing test**

```java
package ru.hbb.authmax.service.avatar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.hbb.authmax.config.AvatarProperties;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.exception.AvatarDisabledException;
import ru.hbb.authmax.exception.AvatarTooLargeException;
import ru.hbb.authmax.exception.UnsupportedAvatarFormatException;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AvatarServiceTest {

    private AvatarProperties props;
    private AvatarImageProcessor processor;
    private AvatarStorageService storage;
    private UserRepository userRepository;
    private TenantRepository tenantRepository;
    private AvatarService service;

    private final UUID uid = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        props = new AvatarProperties();
        props.setEnabled(true);
        processor = mock(AvatarImageProcessor.class);
        storage = mock(AvatarStorageService.class);
        userRepository = mock(UserRepository.class);
        tenantRepository = mock(TenantRepository.class);
        service = new AvatarService(props, processor, storage, userRepository, tenantRepository);

        Tenant tenant = Tenant.builder().tenantKey("acme").build();
        when(tenantRepository.findByTenantKey("acme")).thenReturn(Optional.of(tenant));
        User user = User.builder().uid(uid).email("u@acme.io").build();
        when(userRepository.findActiveByUid(uid)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void uploadStoresProcessedImageAndPersistsKey() {
        when(processor.process(any())).thenReturn(new ProcessedImage(new byte[]{1, 2}, "image/png", "png"));
        when(storage.url(anyString(), anyString(), any())).thenReturn("https://cdn/x.png?v=1");

        AvatarService.AvatarView view = service.upload("acme", uid.toString(), new byte[]{9}, 1);

        verify(storage).put(anyString(), any(), eq("image/png"));
        verify(userRepository).save(argThat(u -> u.getAvatarKey() != null
                && "image/png".equals(u.getAvatarContentType())
                && u.getAvatarUpdatedAt() != null));
        assertThat(view.url()).isEqualTo("https://cdn/x.png?v=1");
    }

    @Test
    void uploadRejectsWhenFeatureDisabledForTenant() {
        Tenant off = Tenant.builder().tenantKey("acme").allowAvatars(false).build();
        when(tenantRepository.findByTenantKey("acme")).thenReturn(Optional.of(off));

        assertThatThrownBy(() -> service.upload("acme", uid.toString(), new byte[]{9}, 1))
                .isInstanceOf(AvatarDisabledException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void uploadRejectsOversizeBeforeProcessing() {
        props.setMaxFileSizeBytes(10);

        assertThatThrownBy(() -> service.upload("acme", uid.toString(), new byte[20], 20))
                .isInstanceOf(AvatarTooLargeException.class);
        verifyNoInteractions(processor);
    }

    @Test
    void uploadRejectsDisallowedFormat() {
        props.setAllowedFormats(java.util.List.of("png"));
        when(processor.sniff(any())).thenReturn("gif");

        assertThatThrownBy(() -> service.upload("acme", uid.toString(), new byte[]{9}, 1))
                .isInstanceOf(UnsupportedAvatarFormatException.class);
    }

    @Test
    void enabledForUsesTenantOverrideThenGlobal() {
        assertThat(service.enabledFor(Tenant.builder().build())).isTrue(); // global true
        assertThat(service.enabledFor(Tenant.builder().allowAvatars(false).build())).isFalse();
        props.setEnabled(false);
        assertThat(service.enabledFor(Tenant.builder().build())).isFalse();
        assertThat(service.enabledFor(Tenant.builder().allowAvatars(true).build())).isTrue();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./mvnw test -Dtest=AvatarServiceTest`
Expected: FAIL — `AvatarService` does not exist.

- [ ] **Step 3: Write `AvatarService`**

```java
package ru.hbb.authmax.service.avatar;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.AvatarProperties;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.exception.AvatarDisabledException;
import ru.hbb.authmax.exception.AvatarTooLargeException;
import ru.hbb.authmax.exception.AuthenticationException;
import ru.hbb.authmax.exception.UnsupportedAvatarFormatException;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the avatar lifecycle: feature gating, validation, image processing, S3 storage,
 * and persistence of the avatar key/content-type/timestamp on the (global) user row.
 */
@Service
@RequiredArgsConstructor
public class AvatarService {

    private final AvatarProperties properties;
    private final AvatarImageProcessor processor;
    private final AvatarStorageService storage;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;

    public record AvatarView(String url, LocalDateTime updatedAt) {}

    /** Three-level precedence: tenant column (if set) > global default. */
    public boolean enabledFor(Tenant tenant) {
        if (tenant.getAllowAvatars() != null) {
            return tenant.getAllowAvatars();
        }
        return properties.isEnabled();
    }

    @Transactional
    public AvatarView upload(String tenantKey, String userUid, byte[] bytes, long declaredSize) {
        requireEnabled(tenantKey);

        long size = Math.max(declaredSize, bytes.length);
        if (size > properties.getMaxFileSizeBytes()) {
            throw new AvatarTooLargeException("Avatar exceeds max size of "
                    + properties.getMaxFileSizeBytes() + " bytes");
        }

        List<String> allowed = properties.getAllowedFormats();
        if (allowed != null && !allowed.isEmpty()) {
            String detected = processor.sniff(bytes);
            if (detected == null || !allowed.contains(detected)) {
                throw new UnsupportedAvatarFormatException("Unsupported avatar format: " + detected);
            }
        }

        ProcessedImage processed = processImage(bytes);

        User user = requireUser(userUid);
        String key = "avatars/" + user.getUid() + "." + processed.extension();
        storage.put(key, processed.bytes(), processed.contentType());

        LocalDateTime now = LocalDateTime.now();
        user.setAvatarKey(key);
        user.setAvatarContentType(processed.contentType());
        user.setAvatarUpdatedAt(now);
        userRepository.save(user);

        return new AvatarView(storage.url(key, processed.contentType(), now), now);
    }

    @Transactional(readOnly = true)
    public AvatarView current(String tenantKey, String userUid) {
        requireEnabled(tenantKey);
        User user = requireUser(userUid);
        return new AvatarView(urlForUser(user),
                user.getAvatarKey() == null ? null : user.getAvatarUpdatedAt());
    }

    @Transactional
    public void delete(String tenantKey, String userUid) {
        requireEnabled(tenantKey);
        User user = requireUser(userUid);
        if (user.getAvatarKey() != null) {
            storage.delete(user.getAvatarKey());
            user.setAvatarKey(null);
            user.setAvatarContentType(null);
            user.setAvatarUpdatedAt(null);
            userRepository.save(user);
        }
    }

    /** Read-time URL for a user's avatar, or null when they have none. */
    public String urlForUser(User user) {
        if (user.getAvatarKey() == null) {
            return null;
        }
        return storage.url(user.getAvatarKey(), user.getAvatarContentType(), user.getAvatarUpdatedAt());
    }

    private ProcessedImage processImage(byte[] bytes) {
        try {
            return processor.process(bytes);
        } catch (IllegalArgumentException e) {
            throw new UnsupportedAvatarFormatException(e.getMessage());
        }
    }

    private void requireEnabled(String tenantKey) {
        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new AuthenticationException("Unknown tenant"));
        if (!enabledFor(tenant)) {
            throw new AvatarDisabledException("Avatar feature is disabled for this tenant");
        }
    }

    private User requireUser(String userUid) {
        return userRepository.findActiveByUid(UUID.fromString(userUid))
                .orElseThrow(() -> new AuthenticationException("User not found"));
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./mvnw test -Dtest=AvatarServiceTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/ru/hbb/authmax/service/avatar/AvatarService.java src/test/java/ru/hbb/authmax/service/avatar/AvatarServiceTest.java
git commit -m "feat(avatar): AvatarService orchestration + feature resolution"
```

---

### Task 7: `AvatarController` + `AvatarResponse` + multipart config + public-path check

**Files:**
- Create: `src/main/java/ru/hbb/authmax/dto/response/user/AvatarResponse.java`
- Create: `src/main/java/ru/hbb/authmax/controller/AvatarController.java`
- Modify: `src/main/resources/application.properties` (multipart limits)
- Test: `src/test/java/ru/hbb/authmax/controller/AvatarControllerIntegrationTest.java`

**Interfaces:**
- Consumes: `AvatarService` (Task 6), `AuthmaxPrincipal`, `TenantContext`.
- Produces: `AvatarResponse{ String url; LocalDateTime updatedAt; }` with `AvatarResponse.from(AvatarService.AvatarView)`; REST endpoints `POST/GET/DELETE /api/v1/user/avatar`.

- [ ] **Step 1: Write `AvatarResponse`**

```java
package ru.hbb.authmax.dto.response.user;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.service.avatar.AvatarService;

import java.time.LocalDateTime;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AvatarResponse {
    private String url;
    private LocalDateTime updatedAt;

    public static AvatarResponse from(AvatarService.AvatarView view) {
        return AvatarResponse.builder()
                .url(view.url())
                .updatedAt(view.updatedAt())
                .build();
    }
}
```

- [ ] **Step 2: Add multipart limits to `application.properties`**

Append (uses env placeholders per project convention):

```properties
# ===== Multipart (avatar upload) =====
spring.servlet.multipart.max-file-size=${MULTIPART_MAX_FILE_SIZE:6MB}
spring.servlet.multipart.max-request-size=${MULTIPART_MAX_REQUEST_SIZE:8MB}
```

- [ ] **Step 3: Write the failing integration test**

```java
package ru.hbb.authmax.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.integration.BaseIntegrationTest;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.security.TenantContext;
import ru.hbb.authmax.service.avatar.AvatarStorageService;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.avatar.enabled=true"})
class AvatarControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    AvatarStorageService storage; // avoid real S3 in tests

    private byte[] png() throws Exception {
        BufferedImage img = new BufferedImage(600, 600, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private AuthmaxPrincipal userPrincipal(User u, String tenantKey) {
        return AuthmaxPrincipal.builder()
                .type(AuthmaxPrincipal.Type.USER)
                .subject(u.getUid().toString())
                .tenantKey(tenantKey)
                .role("USER")
                .email(u.getEmail())
                .build();
    }

    @Test
    void uploadThenGetThenDelete() throws Exception {
        when(storage.url(anyString(), any(), any())).thenReturn("https://cdn/a.png?v=1");
        Tenant tenant = tenantRepository.findByTenantKey("default").orElseThrow();
        User user = userRepository.saveAndFlush(User.builder()
                .uid(UUID.randomUUID()).email("av@ex.com").build());
        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                userPrincipal(user, "default"), null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")));

        TenantContext.set("default");
        try {
            mockMvc.perform(multipart("/api/v1/user/avatar")
                            .file(new MockMultipartFile("file", "a.png", "image/png", png()))
                            .with(authentication(auth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.url").value("https://cdn/a.png?v=1"));

            mockMvc.perform(get("/api/v1/user/avatar").with(authentication(auth)))
                    .andExpect(status().isOk());

            mockMvc.perform(delete("/api/v1/user/avatar").with(authentication(auth)))
                    .andExpect(status().isOk());
        } finally {
            TenantContext.clear();
        }
    }
}
```

Note: if `TenantContext` is reliably populated by `TenantContextFilter` from the principal's tenant during MockMvc, the explicit `set/clear` is belt-and-suspenders; keep it to make the test deterministic.

- [ ] **Step 4: Run test to verify it fails**

Run: `./mvnw test -Dtest=AvatarControllerIntegrationTest`
Expected: FAIL — `AvatarController` does not exist (404 / compilation error).

- [ ] **Step 5: Write `AvatarController`**

```java
package ru.hbb.authmax.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.hbb.authmax.dto.response.common.ApiResponse;
import ru.hbb.authmax.dto.response.user.AvatarResponse;
import ru.hbb.authmax.exception.UnsupportedAvatarFormatException;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.security.TenantContext;
import ru.hbb.authmax.service.avatar.AvatarService;

import java.io.IOException;

/**
 * CRUD for the authenticated user's (global) profile avatar. Each mutating call is gated by the
 * current tenant having the avatar feature enabled (checked inside {@link AvatarService}).
 */
@RestController
@RequestMapping("/api/v1/user/avatar")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER') or hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
public class AvatarController {

    private final AvatarService avatarService;

    @PostMapping
    public ResponseEntity<ApiResponse<AvatarResponse>> upload(
            @AuthenticationPrincipal AuthmaxPrincipal principal,
            @RequestParam("file") MultipartFile file) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UnsupportedAvatarFormatException("Unable to read uploaded file");
        }
        AvatarService.AvatarView view = avatarService.upload(
                TenantContext.require(), principal.getSubject(), bytes, file.getSize());
        return ResponseEntity.ok(ApiResponse.success(AvatarResponse.from(view)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<AvatarResponse>> get(
            @AuthenticationPrincipal AuthmaxPrincipal principal) {
        AvatarService.AvatarView view = avatarService.current(
                TenantContext.require(), principal.getSubject());
        return ResponseEntity.ok(ApiResponse.success(AvatarResponse.from(view)));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal AuthmaxPrincipal principal) {
        avatarService.delete(TenantContext.require(), principal.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Avatar removed"));
    }
}
```

- [ ] **Step 6: Run test to verify it passes**

Run: `./mvnw test -Dtest=AvatarControllerIntegrationTest`
Expected: PASS. If the MockMvc security setup needs the filters, confirm `@AutoConfigureMockMvc` picks up the security chain; the `authentication(auth)` post-processor injects the principal directly.

- [ ] **Step 7: Commit**

```bash
git add src/main/java/ru/hbb/authmax/dto/response/user/AvatarResponse.java src/main/java/ru/hbb/authmax/controller/AvatarController.java src/main/resources/application.properties src/test/java/ru/hbb/authmax/controller/AvatarControllerIntegrationTest.java
git commit -m "feat(avatar): user avatar CRUD controller + multipart limits"
```

---

### Task 8: Admin enable/disable the feature per tenant

**Files:**
- Modify: `src/main/java/ru/hbb/authmax/dto/request/admin/UpdateTenantRequest.java` (add field)
- Modify: `src/main/java/ru/hbb/authmax/service/tenant/TenantService.java` (apply field in `update`)
- Modify: `src/main/java/ru/hbb/authmax/dto/response/admin/TenantResponse.java` (expose field)
- Test: `src/test/java/ru/hbb/authmax/service/tenant/TenantServiceAvatarFlagTest.java`

**Interfaces:**
- Consumes: `Tenant.setAllowAvatars/getAllowAvatars` (Task 2), `UpdateTenantRequest`.
- Produces: `UpdateTenantRequest.getAllowAvatars()`, `TenantResponse.allowAvatars` populated from the entity.

- [ ] **Step 1: Add field to `UpdateTenantRequest`**

Insert after the `autoJoinByDomain` field:

```java
    private Boolean allowAvatars;
```

- [ ] **Step 2: Apply it in `TenantService.update`**

Insert after the `autoJoinByDomain` apply-line:

```java
        if (req.getAllowAvatars() != null) t.setAllowAvatars(req.getAllowAvatars());
```

- [ ] **Step 3: Expose it in `TenantResponse`**

Add the field (after `autoJoinByDomain`):

```java
    private Boolean allowAvatars;
```

And in the `from(...)` builder chain (after `.autoJoinByDomain(...)`):

```java
                .allowAvatars(t.getAllowAvatars())
```

- [ ] **Step 4: Write the failing test**

```java
package ru.hbb.authmax.service.tenant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.hbb.authmax.dto.request.admin.UpdateTenantRequest;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

class TenantServiceAvatarFlagTest extends BaseIntegrationTest {

    @Autowired
    TenantService tenantService;

    @Test
    void updateSetsAllowAvatars() {
        UpdateTenantRequest req = new UpdateTenantRequest();
        req.setAllowAvatars(true);

        Tenant updated = tenantService.update("default", req);

        assertThat(updated.getAllowAvatars()).isTrue();
    }
}
```

- [ ] **Step 5: Run test to verify it fails, then passes**

Run: `./mvnw test -Dtest=TenantServiceAvatarFlagTest`
Expected: FAIL before edits (getter/setter missing), PASS after Steps 1–3 are in place.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/ru/hbb/authmax/dto/request/admin/UpdateTenantRequest.java src/main/java/ru/hbb/authmax/service/tenant/TenantService.java src/main/java/ru/hbb/authmax/dto/response/admin/TenantResponse.java src/test/java/ru/hbb/authmax/service/tenant/TenantServiceAvatarFlagTest.java
git commit -m "feat(avatar): admin enable/disable per tenant via allow_avatars"
```

---

### Task 9: Propagate avatar URL to profile and validate responses

**Files:**
- Modify: `src/main/java/ru/hbb/authmax/dto/response/user/ProfileResponse.java` (add `avatarUrl`)
- Modify: `src/main/java/ru/hbb/authmax/controller/UserController.java` (pass avatar URL into profile)
- Modify: `src/main/java/ru/hbb/authmax/dto/response/validation/ValidateTokenResponse.java` (add `avatarUrl`)
- Modify: `src/main/java/ru/hbb/authmax/controller/ValidationController.java` (DB lookup + URL)
- Test: `src/test/java/ru/hbb/authmax/controller/AvatarPropagationIntegrationTest.java`

**Interfaces:**
- Consumes: `AvatarService.urlForUser(User)` (Task 6), `AvatarService.enabledFor(Tenant)`, `UserRepository.findActiveByUid`, `TenantRepository.findByTenantKey`.
- Produces: `ProfileResponse.avatarUrl` (nullable), `ValidateTokenResponse.avatarUrl` (nullable, `NON_NULL`). New overload `ProfileResponse.from(User, String avatarUrl)`.

- [ ] **Step 1: Add `avatarUrl` to `ProfileResponse` with an overload**

Add field after `lastLoginAt`:

```java
    private String avatarUrl;
```

Add a new factory (keep the existing `from(User)` for callers that don't resolve a URL — have it delegate with null):

```java
    public static ProfileResponse from(User u) {
        return from(u, null);
    }

    public static ProfileResponse from(User u, String avatarUrl) {
        return ProfileResponse.builder()
                .uid(u.getUid().toString())
                .email(u.getEmail())
                .emailVerified(u.getEmailVerified())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .createdAt(u.getCreatedAt())
                .lastLoginAt(u.getLastLoginAt())
                .avatarUrl(avatarUrl)
                .build();
    }
```

Add `@JsonInclude(JsonInclude.Include.NON_NULL)` to the class (import `com.fasterxml.jackson.annotation.JsonInclude`) so `avatarUrl` is omitted when null.

- [ ] **Step 2: Wire the URL into `UserController.profile`**

Inject `AvatarService` (add `private final AvatarService avatarService;` — the class already uses `@RequiredArgsConstructor`) and update `profile`:

```java
    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> profile(@AuthenticationPrincipal AuthmaxPrincipal principal) {
        User user = userService.requireUser(principal.getSubject());
        String avatarUrl = avatarService.urlForUser(user);
        return ResponseEntity.ok(ApiResponse.success(ProfileResponse.from(user, avatarUrl)));
    }
```

Add imports: `ru.hbb.authmax.service.avatar.AvatarService`.
Also update the `updateProfile` return to preserve the URL:

```java
        User updated = userService.updateProfile(principal.getSubject(), request);
        return ResponseEntity.ok(ApiResponse.success(
                ProfileResponse.from(updated, avatarService.urlForUser(updated))));
```

- [ ] **Step 3: Add `avatarUrl` to `ValidateTokenResponse`**

Add field after `roles`:

```java
    private String avatarUrl;
```

(The class already has `@JsonInclude(NON_NULL)`, so absent when null.)

- [ ] **Step 4: Resolve the URL in `ValidationController`**

Inject `UserRepository`, `TenantRepository`, and `AvatarService` (constructor is `@RequiredArgsConstructor`), then, in the success branch (just before building the response), add:

```java
        String avatarUrl = resolveAvatarUrl(claims.getSubject(), tokenTenant);
```

Add the field to the builder chain: `.avatarUrl(avatarUrl)`.

Add the private helper and imports (`ru.hbb.authmax.entity.User`, `ru.hbb.authmax.entity.Tenant`, `ru.hbb.authmax.repository.UserRepository`, `ru.hbb.authmax.repository.TenantRepository`, `ru.hbb.authmax.service.avatar.AvatarService`):

```java
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final AvatarService avatarService;

    /** Avatar URL for the token's user, or null if none / feature disabled for the tenant. */
    private String resolveAvatarUrl(String subjectUid, String tokenTenant) {
        Tenant tenant = tenantRepository.findByTenantKey(tokenTenant).orElse(null);
        if (tenant == null || !avatarService.enabledFor(tenant)) {
            return null;
        }
        return userRepository.findActiveByUid(UUID.fromString(subjectUid))
                .map(avatarService::urlForUser)
                .orElse(null);
    }
```

(`UUID` is already imported in `ValidationController`.)

- [ ] **Step 5: Write the failing integration test**

```java
package ru.hbb.authmax.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.integration.BaseIntegrationTest;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.security.TenantContext;
import ru.hbb.authmax.service.avatar.AvatarStorageService;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.avatar.enabled=true"})
class AvatarPropagationIntegrationTest extends BaseIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    AvatarStorageService storage;

    @Test
    void profileIncludesAvatarUrl() throws Exception {
        when(storage.url(anyString(), any(), any())).thenReturn("https://cdn/p.png?v=9");
        User user = userRepository.saveAndFlush(User.builder()
                .uid(UUID.randomUUID()).email("p@ex.com")
                .avatarKey("avatars/p.png").avatarContentType("image/png")
                .avatarUpdatedAt(LocalDateTime.now()).build());
        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                AuthmaxPrincipal.builder().type(AuthmaxPrincipal.Type.USER)
                        .subject(user.getUid().toString()).tenantKey("default").role("USER")
                        .email(user.getEmail()).build(),
                null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")));

        TenantContext.set("default");
        try {
            mockMvc.perform(get("/api/v1/user/profile").with(authentication(auth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.avatarUrl").value("https://cdn/p.png?v=9"));
        } finally {
            TenantContext.clear();
        }
    }
}
```

- [ ] **Step 6: Run test to verify it fails, then passes**

Run: `./mvnw test -Dtest=AvatarPropagationIntegrationTest`
Expected: FAIL before Steps 1–2, PASS after.

- [ ] **Step 7: Commit**

```bash
git add src/main/java/ru/hbb/authmax/dto/response/user/ProfileResponse.java src/main/java/ru/hbb/authmax/controller/UserController.java src/main/java/ru/hbb/authmax/dto/response/validation/ValidateTokenResponse.java src/main/java/ru/hbb/authmax/controller/ValidationController.java src/test/java/ru/hbb/authmax/controller/AvatarPropagationIntegrationTest.java
git commit -m "feat(avatar): surface avatar URL in profile and validate responses"
```

---

### Task 10: Documentation + env + full build

**Files:**
- Modify: `env.example` (avatar vars)
- Modify: `INTEGRATION.md` (Russian: how services receive the avatar URL)
- Modify: `README.md` (Russian: feature blurb + config)
- Modify: `CLAUDE.md` (Architecture: add avatar feature to the corporate/features section)

**Interfaces:** none (docs only). This task has no unit test; its deliverable is verified by a full build + suite.

- [ ] **Step 1: Add avatar vars to `env.example`**

Append:

```bash
# ===== Profile Avatars =====
APP_AVATAR_ENABLED=false
APP_AVATAR_MAX_FILE_SIZE_BYTES=5242880
# Comma-separated; empty = accept any format. Default png,jpeg (webp/gif need an ImageIO plugin when crop is on).
APP_AVATAR_ALLOWED_FORMATS=png,jpeg
APP_AVATAR_S3_ACCESS_MODE=PUBLIC
APP_AVATAR_S3_ENDPOINT=https://storage.yandexcloud.net
APP_AVATAR_S3_BUCKET=
APP_AVATAR_S3_REGION=ru-central1
APP_AVATAR_S3_ACCESS_KEY=
APP_AVATAR_S3_SECRET_KEY=
APP_AVATAR_S3_PUBLIC_BASE_URL=
APP_AVATAR_S3_PRESIGN_TTL_SECONDS=3600
APP_AVATAR_CROP_ENABLED=true
APP_AVATAR_CROP_WIDTH=512
APP_AVATAR_CROP_HEIGHT=512
APP_AVATAR_CROP_OUTPUT_FORMAT=png
MULTIPART_MAX_FILE_SIZE=6MB
MULTIPART_MAX_REQUEST_SIZE=8MB
```

Also add the property bindings to `application.properties` so the env vars resolve. Append:

```properties
# ===== Profile Avatars =====
app.avatar.enabled=${APP_AVATAR_ENABLED:false}
app.avatar.max-file-size-bytes=${APP_AVATAR_MAX_FILE_SIZE_BYTES:5242880}
app.avatar.allowed-formats=${APP_AVATAR_ALLOWED_FORMATS:png,jpeg}
app.avatar.s3.access-mode=${APP_AVATAR_S3_ACCESS_MODE:PUBLIC}
app.avatar.s3.endpoint=${APP_AVATAR_S3_ENDPOINT:https://storage.yandexcloud.net}
app.avatar.s3.bucket=${APP_AVATAR_S3_BUCKET:}
app.avatar.s3.region=${APP_AVATAR_S3_REGION:ru-central1}
app.avatar.s3.access-key=${APP_AVATAR_S3_ACCESS_KEY:}
app.avatar.s3.secret-key=${APP_AVATAR_S3_SECRET_KEY:}
app.avatar.s3.public-base-url=${APP_AVATAR_S3_PUBLIC_BASE_URL:}
app.avatar.s3.presign-ttl-seconds=${APP_AVATAR_S3_PRESIGN_TTL_SECONDS:3600}
app.avatar.crop.enabled=${APP_AVATAR_CROP_ENABLED:true}
app.avatar.crop.width=${APP_AVATAR_CROP_WIDTH:512}
app.avatar.crop.height=${APP_AVATAR_CROP_HEIGHT:512}
app.avatar.crop.output-format=${APP_AVATAR_CROP_OUTPUT_FORMAT:png}
```

- [ ] **Step 2: Document integration (Russian) in `INTEGRATION.md`**

Add a section describing: the avatar is global per user; enable it per tenant via `PUT /api/v1/admin/tenant/{tenantKey}` with `{"allowAvatars": true}`; users manage their icon at `POST/GET/DELETE /api/v1/user/avatar` (multipart `file`); and every service automatically receives `avatarUrl` in both `GET /api/v1/user/profile` and the `POST /api/v1/validate` response (absent when the user has no icon or the tenant has the feature off). Include a short curl example for upload and a JSON sample of the `validate` response containing `avatarUrl`.

- [ ] **Step 3: Add a feature blurb to `README.md`** (Russian) — one paragraph under features + the `APP_AVATAR_*` config table rows.

- [ ] **Step 4: Update `CLAUDE.md`** — in the "Corporate authentication (per-tenant)" area or a new short "Profile avatars" subsection, note: global-per-user icon in Yandex S3, per-tenant `allow_avatars` flag (three-level precedence), config `app.avatar.*` with PUBLIC/PRESIGNED modes, `service/avatar/` package, URL surfaced in profile + validate, migration `V6`.

- [ ] **Step 5: Full build + test**

Run: `JAVA_HOME=/Users/doroshkom/jdk/21 ./mvnw clean verify` (Docker required for Testcontainers; JDK 21 per project memory)
Expected: BUILD SUCCESS, all tests green.

- [ ] **Step 6: Commit**

```bash
git add env.example src/main/resources/application.properties INTEGRATION.md README.md CLAUDE.md
git commit -m "docs(avatar): env, integration, README, and CLAUDE notes for avatars"
```

---

## Self-Review

**Spec coverage:**
- One global avatar per user → Task 2 (columns on `users`), Task 6 (`urlForUser`). ✓
- S3 storage in Yandex Cloud → Task 5 (S3 impl + client beans). ✓
- Auto-crop to configurable 512×512 → Task 3 (`AvatarImageProcessor`), Task 1 (`Crop` config). ✓
- Config-driven & independently disable-able (crop off, formats off, size always on) → Task 1 + Task 3 (passthrough) + Task 6 (validation order). ✓
- PUBLIC vs PRESIGNED as global config → Task 1 (`AccessMode`), Task 5 (`url()`). ✓
- Per-tenant enable API → Task 8 (extends tenant update). ✓
- Avatar CRUD API → Task 7. ✓
- Show on all services → Task 9 (profile + validate). ✓
- Validate does DB lookup (not JWT claim) → Task 9 Step 4. ✓
- Keys in `app.avatar.s3.*` → Task 1 + Task 10. ✓
- Migration not entity-only → Task 2 (`V6`). ✓

**Placeholder scan:** No TBD/TODO; every code step has complete code. Task 10 doc steps 2–4 describe prose content to write (acceptable — they are documentation deliverables, not code), with explicit required contents.

**Type consistency:** `AvatarService.AvatarView(url, updatedAt)` used consistently in Tasks 6/7/9. `ProcessedImage(bytes, contentType, extension)` consistent in Tasks 3/5/6. `AvatarStorageService.{put,delete,url}` signatures consistent across Tasks 5/6/7/9. `enabledFor(Tenant)` / `urlForUser(User)` names consistent in Tasks 6/9. Exception codes/statuses fixed in Task 4 and reused. `allowAvatars` field name consistent across entity/DTOs (Tasks 2/8).
