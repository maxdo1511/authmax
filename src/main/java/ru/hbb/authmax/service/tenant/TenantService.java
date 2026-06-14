package ru.hbb.authmax.service.tenant;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.dto.request.admin.CreateTenantRequest;
import ru.hbb.authmax.dto.request.admin.UpdateTenantRequest;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.exception.TenantNotFoundException;
import ru.hbb.authmax.repository.TenantRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService {

    private final TenantRepository tenantRepository;

    @Transactional
    public Tenant create(CreateTenantRequest req) {
        if (tenantRepository.findByTenantKey(req.getTenantKey()).isPresent()) {
            throw new AuthmaxException("Tenant with this key already exists",
                    "TENANT_ALREADY_EXISTS", HttpStatus.CONFLICT);
        }
        Tenant t = Tenant.builder()
                .tenantKey(req.getTenantKey())
                .name(req.getName())
                .description(req.getDescription())
                .isActive(true)
                .requireEmailVerification(req.getRequireEmailVerification())
                .allowRegistration(req.getAllowRegistration() != null ? req.getAllowRegistration() : true)
                .allowPasswordAuth(req.getAllowPasswordAuth() != null ? req.getAllowPasswordAuth() : true)
                .allowOauth(req.getAllowOauth() != null ? req.getAllowOauth() : false)
                .require2fa(req.getRequire2fa())
                .allowApiKeyAuth(req.getAllowApiKeyAuth() != null ? req.getAllowApiKeyAuth() : true)
                .jwtAccessTtlSeconds(req.getJwtAccessTtlSeconds())
                .jwtRefreshTtlSeconds(req.getJwtRefreshTtlSeconds())
                .emailVerificationTtlHours(req.getEmailVerificationTtlHours() != null
                        ? req.getEmailVerificationTtlHours() : 24)
                .passwordResetTtlHours(req.getPasswordResetTtlHours() != null
                        ? req.getPasswordResetTtlHours() : 2)
                .maxLoginAttempts(req.getMaxLoginAttempts() != null ? req.getMaxLoginAttempts() : 5)
                .lockoutDurationMinutes(req.getLockoutDurationMinutes() != null
                        ? req.getLockoutDurationMinutes() : 30)
                .build();
        Tenant saved = tenantRepository.save(t);
        log.info("Created tenant key={} id={}", saved.getTenantKey(), saved.getId());
        return saved;
    }

    public Tenant get(String tenantKey) {
        return tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> TenantNotFoundException.byKey(tenantKey));
    }

    @Transactional
    public Tenant update(String tenantKey, UpdateTenantRequest req) {
        Tenant t = get(tenantKey);
        if (req.getName() != null) t.setName(req.getName());
        if (req.getDescription() != null) t.setDescription(req.getDescription());
        if (req.getIsActive() != null) t.setIsActive(req.getIsActive());
        if (req.getRequireEmailVerification() != null) t.setRequireEmailVerification(req.getRequireEmailVerification());
        if (req.getAllowRegistration() != null) t.setAllowRegistration(req.getAllowRegistration());
        if (req.getAllowPasswordAuth() != null) t.setAllowPasswordAuth(req.getAllowPasswordAuth());
        if (req.getAllowOauth() != null) t.setAllowOauth(req.getAllowOauth());
        if (req.getRequire2fa() != null) t.setRequire2fa(req.getRequire2fa());
        if (req.getAllowApiKeyAuth() != null) t.setAllowApiKeyAuth(req.getAllowApiKeyAuth());
        if (req.getJwtAccessTtlSeconds() != null) t.setJwtAccessTtlSeconds(req.getJwtAccessTtlSeconds());
        if (req.getJwtRefreshTtlSeconds() != null) t.setJwtRefreshTtlSeconds(req.getJwtRefreshTtlSeconds());
        if (req.getEmailVerificationTtlHours() != null) t.setEmailVerificationTtlHours(req.getEmailVerificationTtlHours());
        if (req.getPasswordResetTtlHours() != null) t.setPasswordResetTtlHours(req.getPasswordResetTtlHours());
        if (req.getMaxLoginAttempts() != null) t.setMaxLoginAttempts(req.getMaxLoginAttempts());
        if (req.getLockoutDurationMinutes() != null) t.setLockoutDurationMinutes(req.getLockoutDurationMinutes());
        return tenantRepository.save(t);
    }
}
