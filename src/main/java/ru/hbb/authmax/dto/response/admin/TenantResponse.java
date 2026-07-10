package ru.hbb.authmax.dto.response.admin;

import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.AuthDelivery;
import ru.hbb.authmax.entity.RegistrationMode;
import ru.hbb.authmax.entity.Tenant;

import java.time.LocalDateTime;

@Data
@Builder
public class TenantResponse {
    private Long id;
    private String tenantKey;
    private String name;
    private String description;
    private Boolean isActive;
    private Boolean requireEmailVerification;
    private Boolean allowRegistration;
    private Boolean allowPasswordAuth;
    private Boolean allowOauth;
    private Boolean require2fa;
    private Boolean allowApiKeyAuth;
    private AuthDelivery authDelivery;
    private RegistrationMode registrationMode;
    private Boolean autoJoinByDomain;
    private Boolean allowAvatars;
    private Integer jwtAccessTtlSeconds;
    private Integer jwtRefreshTtlSeconds;
    private Integer emailVerificationTtlHours;
    private Integer passwordResetTtlHours;
    private Integer maxLoginAttempts;
    private Integer lockoutDurationMinutes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static TenantResponse from(Tenant t) {
        return TenantResponse.builder()
                .id(t.getId())
                .tenantKey(t.getTenantKey())
                .name(t.getName())
                .description(t.getDescription())
                .isActive(t.getIsActive())
                .requireEmailVerification(t.getRequireEmailVerification())
                .allowRegistration(t.getAllowRegistration())
                .allowPasswordAuth(t.getAllowPasswordAuth())
                .allowOauth(t.getAllowOauth())
                .require2fa(t.getRequire2fa())
                .allowApiKeyAuth(t.getAllowApiKeyAuth())
                .authDelivery(t.getAuthDelivery())
                .registrationMode(t.getRegistrationMode())
                .autoJoinByDomain(t.getAutoJoinByDomain())
                .allowAvatars(t.getAllowAvatars())
                .jwtAccessTtlSeconds(t.getJwtAccessTtlSeconds())
                .jwtRefreshTtlSeconds(t.getJwtRefreshTtlSeconds())
                .emailVerificationTtlHours(t.getEmailVerificationTtlHours())
                .passwordResetTtlHours(t.getPasswordResetTtlHours())
                .maxLoginAttempts(t.getMaxLoginAttempts())
                .lockoutDurationMinutes(t.getLockoutDurationMinutes())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }
}
