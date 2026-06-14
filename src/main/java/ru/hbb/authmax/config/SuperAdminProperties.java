package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Credentials for the platform-level super-admin (static UI at {@code /admin/}).
 * Not stored in the database — read from properties / env vars only. Disabled when
 * {@code username} or {@code password} is blank.
 */
@Configuration
@ConfigurationProperties(prefix = "app.superadmin")
@Data
public class SuperAdminProperties {

    private String username;

    /**
     * Plain password. Prefer setting through env (APP_SUPERADMIN_PASSWORD) so it never
     * lands in version control.
     */
    private String password;

    /**
     * BCrypt hash. If set, {@link #password} is ignored. Use to keep the secret out of
     * env in shared dashboards.
     */
    private String passwordHash;

    /**
     * Access-token TTL (seconds) for super-admin sessions.
     */
    private int sessionTtlSeconds = 3600;

    public boolean isEnabled() {
        return username != null && !username.isBlank()
                && ((password != null && !password.isBlank())
                    || (passwordHash != null && !passwordHash.isBlank()));
    }
}
