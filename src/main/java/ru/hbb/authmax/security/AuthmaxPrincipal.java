package ru.hbb.authmax.security;

import lombok.Builder;
import lombok.Value;

/**
 * Principal placed in the SecurityContext for authenticated requests.
 * Subjects are either real users (via JWT) or API-key callers (via {@code X-API-Key}).
 */
@Value
@Builder
public class AuthmaxPrincipal {

    public enum Type {
        USER,
        API_KEY
    }

    Type type;

    /**
     * For USER: UUID of the user.
     * For API_KEY: hash prefix of the key.
     */
    String subject;

    String tenantKey;

    /**
     * For USER: USER/TENANT_ADMIN/ADMIN.
     * For API_KEY: SERVICE (default).
     */
    String role;

    /**
     * For USER only.
     */
    String email;

    /**
     * For API_KEY only — scopes granted to this key.
     */
    java.util.List<String> scopes;
}
