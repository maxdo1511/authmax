package ru.hbb.authmax.security;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.hbb.authmax.config.SecurityProperties;
import ru.hbb.authmax.repository.UserRepository;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads {@code users.token_version} for JWT validation, caching the result for a configurable
 * window. The window's upper bound determines how long a stale access token can survive after
 * {@code POST /api/v1/user/logout-all}.
 *
 * Cache is in-memory per JVM; replicas don't share it. With the default 10s TTL the effective
 * worst-case logout latency across a cluster is one TTL window.
 */
@Service
@RequiredArgsConstructor
public class TokenVersionService {

    private final UserRepository userRepository;
    private final SecurityProperties securityProperties;

    private record Entry(int version, long expiresAtNanos) {}

    private final ConcurrentHashMap<UUID, Entry> cache = new ConcurrentHashMap<>();

    /**
     * Returns true if the supplied claim matches the current version. Unknown users return false
     * (the JWT was issued for an account that no longer exists).
     */
    public boolean matches(UUID uid, int claimedVersion) {
        Integer current = current(uid);
        return current != null && current == claimedVersion;
    }

    public Integer current(UUID uid) {
        long ttlNanos = securityProperties.getTokenVersionCacheTtlSeconds() * 1_000_000_000L;
        long now = System.nanoTime();
        if (ttlNanos > 0) {
            Entry cached = cache.get(uid);
            if (cached != null && cached.expiresAtNanos > now) {
                return cached.version;
            }
        }
        Integer fromDb = userRepository.findTokenVersionByUid(uid).orElse(null);
        if (fromDb != null && ttlNanos > 0) {
            cache.put(uid, new Entry(fromDb, now + ttlNanos));
        }
        return fromDb;
    }

    /**
     * Drop a user from the cache so the next request re-reads from DB. Call this from
     * {@code logout-all} after bumping the column.
     */
    public void invalidate(UUID uid) {
        cache.remove(uid);
    }
}
