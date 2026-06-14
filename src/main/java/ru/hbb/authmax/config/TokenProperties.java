package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Lengths and sizes of one-shot tokens (verification, password reset, refresh, 2FA code).
 * Tunable per environment.
 */
@Configuration
@ConfigurationProperties(prefix = "app.token")
@Data
public class TokenProperties {

    /**
     * Length (bytes of entropy) of email verification tokens. Default 32 → ~256 bits.
     */
    private int verificationBytes = 32;

    /**
     * Length (bytes of entropy) of password reset tokens.
     */
    private int passwordResetBytes = 32;

    /**
     * Number of digits in the email-based 2FA code (default: 6).
     */
    private int twoFactorCodeDigits = 6;

    /**
     * TTL of a 2FA code in minutes (default: 5).
     */
    private int twoFactorTtlMinutes = 5;
}
