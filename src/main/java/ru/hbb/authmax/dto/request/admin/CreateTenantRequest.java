package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import ru.hbb.authmax.entity.AuthDelivery;
import ru.hbb.authmax.entity.RegistrationMode;

@Data
public class CreateTenantRequest {

    @NotBlank
    @Pattern(regexp = "^[a-z0-9][a-z0-9_-]{1,98}$",
            message = "tenantKey must be lowercase alphanumerics, hyphens or underscores")
    @Size(max = 100)
    private String tenantKey;

    @NotBlank
    @Size(max = 255)
    private String name;

    @Size(max = 2000)
    private String description;

    // Optional settings — null = inherit global defaults
    private Boolean requireEmailVerification;
    private Boolean allowRegistration;
    private Boolean allowPasswordAuth;
    private Boolean allowOauth;
    private Boolean require2fa;
    private Boolean allowApiKeyAuth;

    // Corporate settings (null = use defaults: HEADER delivery, OPEN registration, no auto-join)
    private AuthDelivery authDelivery;
    private RegistrationMode registrationMode;
    private Boolean autoJoinByDomain;

    private Integer jwtAccessTtlSeconds;
    private Integer jwtRefreshTtlSeconds;
    private Integer emailVerificationTtlHours;
    private Integer passwordResetTtlHours;
    private Integer maxLoginAttempts;
    private Integer lockoutDurationMinutes;
}
