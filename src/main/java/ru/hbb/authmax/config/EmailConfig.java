package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Email Configuration properties.
 * Email settings are configured via Spring Boot's built-in properties (spring.mail.*)
 * This config is for application-specific email settings.
 */
@Configuration
@ConfigurationProperties(prefix = "app.email")
@Data
public class EmailConfig {

    /**
     * From address for emails (default: noreply@authmax.local)
     */
    private String fromAddress = "noreply@authmax.local";

    /**
     * From name for emails (default: AuthMax)
     */
    private String fromName = "AuthMax";

    /**
     * Enable email sending (default: true)
     * Set to false for testing without actual email sending
     */
    private boolean enabled = true;

    /**
     * Base URL inserted into outgoing email links (e.g. https://app.example.com).
     * Templates reference it via {{base_url}}.
     */
    private String baseUrl = "http://localhost:3000";

    private Templates templates = new Templates();

    @Data
    public static class Templates {
        private Template verification = new Template(
                "Verify your email",
                "Hi {{name}},\n\nPlease verify your email by following this link:\n"
                        + "{{base_url}}/verify-email?token={{token}}\n\nThe link expires in {{ttl_hours}}h.\n"
        );
        private Template passwordReset = new Template(
                "Reset your password",
                "Hi {{name}},\n\nYou requested a password reset. Use the link below:\n"
                        + "{{base_url}}/reset-password?token={{token}}\n\nThe link expires in {{ttl_hours}}h.\n"
                        + "If you did not request this, ignore this email.\n"
        );
        private Template twoFactor = new Template(
                "Your 2FA code",
                "Hi {{name}},\n\nYour verification code is: {{code}}\n\nIt expires in {{ttl_minutes}} minutes.\n"
        );
        private Template invitation = new Template(
                "You're invited to {{tenant_name}}",
                "Hello,\n\nYou have been invited to join {{tenant_name}}.\n"
                        + "Complete your registration here:\n"
                        + "{{base_url}}/register?tenant={{tenant_key}}&invite={{token}}\n\n"
                        + "The invitation expires in {{ttl_hours}}h.\n"
        );
    }

    @Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class Template {
        private String subject;
        private String body;
    }
}
