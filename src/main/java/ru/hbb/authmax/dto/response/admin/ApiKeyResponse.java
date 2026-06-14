package ru.hbb.authmax.dto.response.admin;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.ApiKey;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiKeyResponse {
    private Long id;
    private String name;
    private String description;
    private String keyPrefix;
    private List<String> scopes;
    private Boolean isActive;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime lastUsedAt;

    /**
     * Plaintext key — returned ONLY on creation, never on subsequent reads.
     */
    private String plaintext;

    public static ApiKeyResponse of(ApiKey k) {
        return ApiKeyResponse.builder()
                .id(k.getId())
                .name(k.getName())
                .description(k.getDescription())
                .keyPrefix(k.getKeyPrefix())
                .scopes(k.getScopes())
                .isActive(k.getIsActive())
                .expiresAt(k.getExpiresAt())
                .createdAt(k.getCreatedAt())
                .lastUsedAt(k.getLastUsedAt())
                .build();
    }

    public static ApiKeyResponse ofIssued(ApiKey k, String plaintext) {
        ApiKeyResponse r = of(k);
        r.setPlaintext(plaintext);
        return r;
    }
}
