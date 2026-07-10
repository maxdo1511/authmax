package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.Size;
import lombok.Data;
import ru.hbb.authmax.entity.AuthDelivery;
import ru.hbb.authmax.entity.RegistrationMode;

/**
 * Patch-style update for tenant settings. Only non-null fields are applied.
 */
@Data
public class UpdateTenantRequest {

    @Size(max = 255)
    private String name;

    @Size(max = 2000)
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
}
