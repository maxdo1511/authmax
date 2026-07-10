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
