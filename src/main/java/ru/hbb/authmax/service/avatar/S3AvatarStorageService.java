package ru.hbb.authmax.service.avatar;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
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

    public S3AvatarStorageService(AvatarProperties properties,
                                  @Autowired(required = false) S3Client s3Client,
                                  @Autowired(required = false) S3Presigner presigner) {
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
