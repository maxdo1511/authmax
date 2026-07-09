package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Tenant entity representing a client application.
 * Each tenant has individual settings and configuration.
 */
@Entity
@Table(name = "tenants")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_key", nullable = false, unique = true, length = 100)
    private String tenantKey;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // ===== Tenant-specific Settings (override global) =====

    @Column(name = "require_email_verification")
    private Boolean requireEmailVerification;

    @Column(name = "allow_registration")
    @Builder.Default
    private Boolean allowRegistration = true;

    @Column(name = "allow_password_auth")
    @Builder.Default
    private Boolean allowPasswordAuth = true;

    @Column(name = "allow_oauth")
    @Builder.Default
    private Boolean allowOauth = false;

    @Column(name = "require_2fa")
    private Boolean require2fa;

    @Column(name = "allow_api_key_auth")
    @Builder.Default
    private Boolean allowApiKeyAuth = false;

    // ===== Corporate / delivery settings =====

    /**
     * How tokens are delivered to this tenant's clients (header vs HttpOnly cookie).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "auth_delivery", nullable = false, length = 16)
    @Builder.Default
    private AuthDelivery authDelivery = AuthDelivery.HEADER;

    /**
     * Who may create accounts in this tenant. Supersedes {@link #allowRegistration}
     * ({@code allowRegistration == false} is treated as {@link RegistrationMode#DISABLED}).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "registration_mode", nullable = false, length = 32)
    @Builder.Default
    private RegistrationMode registrationMode = RegistrationMode.OPEN;

    /**
     * When true, an existing user whose email domain matches the allow-list is automatically
     * granted membership in this tenant on first authentication, without an admin adding them.
     */
    @Column(name = "auto_join_by_domain", nullable = false)
    @Builder.Default
    private Boolean autoJoinByDomain = false;

    /**
     * Per-tenant override for the avatar feature. Null = fall back to the global
     * {@code app.avatar.enabled} default (three-level precedence, like {@link #require2fa}).
     */
    @Column(name = "allow_avatars")
    private Boolean allowAvatars;

    // ===== Token Settings =====

    @Column(name = "jwt_access_ttl_seconds")
    private Integer jwtAccessTtlSeconds;

    @Column(name = "jwt_refresh_ttl_seconds")
    private Integer jwtRefreshTtlSeconds;

    // ===== Email Verification Settings =====

    @Column(name = "email_verification_ttl_hours")
    @Builder.Default
    private Integer emailVerificationTtlHours = 24;

    @Column(name = "password_reset_ttl_hours")
    @Builder.Default
    private Integer passwordResetTtlHours = 2;

    // ===== Rate Limiting =====

    @Column(name = "max_login_attempts")
    @Builder.Default
    private Integer maxLoginAttempts = 5;

    @Column(name = "lockout_duration_minutes")
    @Builder.Default
    private Integer lockoutDurationMinutes = 30;
}
