package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Settings for admin-issued tenant invitations (INVITE_ONLY registration).
 */
@Configuration
@ConfigurationProperties(prefix = "app.invitation")
@Data
public class InvitationProperties {

    /** How long an invitation link stays valid, in hours (default: 72). */
    private int ttlHours = 72;

    /** Bytes of entropy in the invitation token (default: 32 → ~256 bits). */
    private int tokenBytes = 32;
}
