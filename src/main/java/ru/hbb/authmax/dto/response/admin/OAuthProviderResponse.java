package ru.hbb.authmax.dto.response.admin;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.OAuthProvider;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read view of an OAuth provider. Notice {@code clientSecret} is intentionally absent —
 * the secret is write-only and never returned by the API.
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OAuthProviderResponse {
    private Long id;
    private String providerName;
    private String clientId;
    private Boolean isActive;
    private String authorizationUri;
    private String tokenUri;
    private String userInfoUri;
    private List<String> scopes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static OAuthProviderResponse from(OAuthProvider p) {
        return OAuthProviderResponse.builder()
                .id(p.getId())
                .providerName(p.getProviderName())
                .clientId(p.getClientId())
                .isActive(p.getIsActive())
                .authorizationUri(p.getAuthorizationUri())
                .tokenUri(p.getTokenUri())
                .userInfoUri(p.getUserInfoUri())
                .scopes(p.getScopes())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }
}
