package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Settings for cookie-based token delivery. Only relevant for tenants whose
 * {@code auth_delivery = COOKIE}; header-mode tenants ignore all of this.
 */
@Configuration
@ConfigurationProperties(prefix = "app.security.cookie")
@Data
public class CookieProperties {

    /** Name of the HttpOnly cookie carrying the JWT access token. */
    private String accessCookieName = "am_access";

    /** Name of the HttpOnly cookie carrying the refresh token. */
    private String refreshCookieName = "am_refresh";

    /**
     * Path the refresh cookie is scoped to. Limiting it to the auth endpoints means the browser
     * only attaches the long-lived token to refresh/logout calls, not every API request.
     */
    private String refreshCookiePath = "/api/v1/auth";

    /**
     * Mark cookies {@code Secure} (sent only over HTTPS). MUST be true in production; set false
     * for local http development.
     */
    private boolean secure = true;

    /** {@code SameSite} attribute. {@code Strict} blocks cross-site sending (recommended). */
    private String sameSite = "Strict";

    /**
     * Optional explicit cookie {@code Domain} attribute (e.g. {@code .company.com} to share across
     * subdomains). Blank → host-only cookie (the safest default).
     */
    private String domain = "";

    /**
     * Enable CSRF protection for cookie-authenticated, state-changing requests: the request's
     * {@code Origin} must match one of the tenant's registered cookie origins. On by default.
     */
    private boolean csrfProtection = true;
}
