package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Feature Flag Configuration properties loaded from application.properties or env file.
 * Maps properties with prefix "app.feature"
 * These are global defaults that can be overridden per tenant.
 */
@Configuration
@ConfigurationProperties(prefix = "app.feature")
@Data
public class FeatureFlagConfig {

    /**
     * Enable 2FA via email option (default: true)
     */
    private boolean twoFaEmail = true;

    /**
     * Require email verification before allowing login (default: true)
     */
    private boolean requireEmailVerify = true;

    /**
     * Allow users to change their email address (default: true)
     */
    private boolean allowChangeEmail = true;

    /**
     * Allow users to change their password (default: true)
     */
    private boolean allowChangePassword = true;

    /**
     * Allow users to change their name (default: true)
     */
    private boolean allowChangeName = true;
}
