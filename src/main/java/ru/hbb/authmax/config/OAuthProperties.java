package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.oauth")
@Data
public class OAuthProperties {

    /**
     * Public-facing base URL of THIS AuthMax instance. Used to build the redirect_uri sent to
     * the OAuth provider. Must be the exact value registered in the provider's developer
     * console (e.g. https://authmax.example.com).
     */
    private String callbackBaseUrl = "http://localhost:8080";

    /**
     * TTL of the opaque state token issued during /authorize and verified during /callback.
     */
    private int stateTtlSeconds = 600;

    /**
     * Where the client lands after successful OAuth login, if the caller of /authorize didn't
     * provide an explicit redirect. The tokens are appended as URL fragment.
     */
    private String defaultPostLoginRedirect = "http://localhost:3000/oauth/finish";

    /**
     * If true, callers of /authorize may pass any {@code redirect} parameter. If false, the
     * parameter is ignored and {@code defaultPostLoginRedirect} is always used. Open-redirect
     * mitigation — keep false in production until you wire up per-tenant allowlists.
     */
    private boolean allowDynamicRedirect = true;
}
