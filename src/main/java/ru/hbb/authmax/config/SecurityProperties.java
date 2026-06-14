package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Security-related properties: public endpoint patterns, CORS, BCrypt cost factor.
 * All are overridable through application.properties / env vars so the service can be deployed
 * with stricter or looser defaults per environment.
 */
@Configuration
@ConfigurationProperties(prefix = "app.security")
@Data
public class SecurityProperties {

    /**
     * Ant-style patterns that bypass authentication. Defaults cover the public auth/oauth
     * surface and actuator health/info. Override via env {@code APP_SECURITY_PUBLIC_PATHS}
     * (comma-separated) when you need to expose additional unauthenticated endpoints.
     */
    private List<String> publicPaths = new ArrayList<>(List.of(
            "/api/v1/auth/**",
            "/api/v1/oauth2/**",
            "/api/v1/admin/super/login",
            "/admin/**",
            "/actuator/health",
            "/actuator/info"
    ));

    /**
     * Endpoints that bypass the Spring Security AuthenticationEntryPoint but require their own
     * out-of-band proof (e.g. {@code X-Admin-Key} for tenant bootstrap). Whitelisted so callers
     * don't have to also present a JWT.
     */
    private List<String> bootstrapPaths = new ArrayList<>(List.of(
            "/api/v1/admin/tenant"
    ));

    /**
     * BCrypt cost factor. Higher = slower hashing = more brute-force resistance. Default 12.
     */
    private int bcryptCost = 12;

    /**
     * How long (seconds) the JWT validator may cache a user's token_version before re-reading
     * from the database. Smaller = faster logout-from-all-devices, but more DB load.
     * 0 = no cache (one query per authenticated request).
     */
    private int tokenVersionCacheTtlSeconds = 10;

    private Cors cors = new Cors();

    @Data
    public static class Cors {
        private boolean enabled = true;

        private List<String> allowedOrigins = new ArrayList<>(List.of(
                "http://localhost:3000",
                "http://localhost:8080"
        ));

        private List<String> allowedMethods = new ArrayList<>(List.of(
                "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"
        ));

        private List<String> allowedHeaders = new ArrayList<>(List.of(
                "Authorization", "Content-Type", "X-API-Key", "X-Tenant-Key"
        ));

        private boolean allowCredentials = true;

        private long maxAgeSeconds = 3600L;
    }
}
