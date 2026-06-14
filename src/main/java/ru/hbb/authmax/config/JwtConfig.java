package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * JWT Configuration properties loaded from application.properties or env file.
 * Maps properties with prefix "app.jwt"
 */
@Configuration
@ConfigurationProperties(prefix = "app.jwt")
@Data
public class JwtConfig {

    /**
     * Access token TTL in seconds (default: 900 = 15 minutes)
     */
    private int accessTtl = 900;

    /**
     * Refresh token TTL in seconds (default: 2592000 = 30 days)
     */
    private int refreshTtl = 2592000;

    /**
     * JWT issuer (default: auth-service)
     */
    private String issuer = "auth-service";

    /**
     * JWT secret for signing tokens
     * IMPORTANT: Should be a strong secret in production
     */
    private String secret;

    /**
     * Get access token TTL in milliseconds
     */
    public long getAccessTtlMillis() {
        return (long) accessTtl * 1000;
    }

    /**
     * Get refresh token TTL in milliseconds
     */
    public long getRefreshTtlMillis() {
        return (long) refreshTtl * 1000;
    }
}
