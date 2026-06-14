package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.api-key")
@Data
public class ApiKeyProperties {

    /**
     * Prefix prepended to every freshly issued API key (visible in the UI/logs).
     * The hash stored in DB does NOT include this prefix.
     */
    private String prefix = "ak_live_";

    /**
     * Length of the random secret part (URL-safe base64 chars). Default 40 → ~240 bits.
     */
    private int secretLength = 40;

    /**
     * HTTP header carrying the API key.
     */
    private String header = "X-API-Key";

    /**
     * Default scopes granted when a tenant admin creates a key without specifying any.
     */
    private java.util.List<String> defaultScopes = new java.util.ArrayList<>(java.util.List.of(
            "validate_token"
    ));
}
