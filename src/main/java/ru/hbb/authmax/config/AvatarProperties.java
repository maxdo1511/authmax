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
