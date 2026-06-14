package ru.hbb.authmax.service.apikey;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.ApiKeyProperties;
import ru.hbb.authmax.entity.ApiKey;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.repository.ApiKeyRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Issues, hashes and validates API keys. The plaintext key is shown to the caller exactly once,
 * at creation time. Only its SHA-256 hash is persisted.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ApiKeyService {

    private final ApiKeyRepository apiKeyRepository;
    private final ApiKeyProperties properties;
    private final SecureRandom random = new SecureRandom();

    public record IssuedApiKey(ApiKey entity, String plaintext) {
    }

    /**
     * Create and persist a new API key for the given tenant.
     */
    @Transactional
    public IssuedApiKey issue(Tenant tenant, User createdBy, String name, String description,
                              List<String> scopes, LocalDateTime expiresAt) {
        String plaintext = generatePlaintext();
        String hash = hash(plaintext);

        List<String> effectiveScopes = (scopes == null || scopes.isEmpty())
                ? properties.getDefaultScopes()
                : scopes;

        ApiKey key = ApiKey.builder()
                .tenant(tenant)
                .createdBy(createdBy)
                .name(name)
                .description(description)
                .scopes(effectiveScopes)
                .keyHash(hash)
                .keyPrefix(properties.getPrefix() + plaintext.substring(properties.getPrefix().length(),
                        Math.min(plaintext.length(), properties.getPrefix().length() + 6)))
                .isActive(true)
                .expiresAt(expiresAt)
                .build();

        apiKeyRepository.save(key);
        log.info("Issued API key id={} for tenant={}", key.getId(), tenant.getTenantKey());
        return new IssuedApiKey(key, plaintext);
    }

    @Transactional
    public Optional<ApiKey> validate(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return Optional.empty();
        }
        String hash = hash(plaintext);
        Optional<ApiKey> found = apiKeyRepository.findValidByKeyHash(hash, LocalDateTime.now());
        found.ifPresent(k -> apiKeyRepository.touchLastUsed(k.getId(), LocalDateTime.now()));
        return found;
    }

    @Transactional
    public void revoke(Long id) {
        apiKeyRepository.findById(id).ifPresent(k -> {
            k.setIsActive(false);
            apiKeyRepository.save(k);
        });
    }

    public List<ApiKey> listForTenant(Tenant tenant) {
        return apiKeyRepository.findAllByTenant(tenant);
    }

    private String generatePlaintext() {
        byte[] bytes = new byte[properties.getSecretLength()];
        random.nextBytes(bytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return properties.getPrefix() + secret;
    }

    private String hash(String plaintext) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] out = digest.digest(plaintext.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(out);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
