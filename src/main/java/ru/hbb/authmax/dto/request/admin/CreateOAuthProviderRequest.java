package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class CreateOAuthProviderRequest {

    @NotBlank
    @Size(max = 50)
    private String providerName;

    @NotBlank
    @Size(max = 255)
    private String clientId;

    @NotBlank
    @Size(max = 255)
    private String clientSecret;

    /** Optional; falls back to provider well-known if null. */
    private String authorizationUri;

    private String tokenUri;

    private String userInfoUri;

    /** Null/empty → use provider's default scopes. */
    private List<String> scopes;

    private Boolean isActive;
}
