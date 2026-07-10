package ru.hbb.authmax.service.avatar;

import java.time.LocalDateTime;

/** Storage port for avatar objects. Backed by S3 in production, mocked in tests. */
public interface AvatarStorageService {

    void put(String key, byte[] bytes, String contentType);

    void delete(String key);

    /** Derive a browser-usable URL for the stored object per the configured access mode. */
    String url(String key, String contentType, LocalDateTime updatedAt);
}
