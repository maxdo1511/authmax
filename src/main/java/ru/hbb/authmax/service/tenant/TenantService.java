package ru.hbb.authmax.service.tenant;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.dto.request.admin.CreateTenantRequest;
import ru.hbb.authmax.dto.request.admin.UpdateTenantRequest;
import ru.hbb.authmax.entity.AuthDelivery;
import ru.hbb.authmax.entity.RegistrationMode;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.TenantCookieOrigin;
import ru.hbb.authmax.entity.TenantEmailDomain;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.exception.TenantNotFoundException;
import ru.hbb.authmax.repository.TenantCookieOriginRepository;
import ru.hbb.authmax.repository.TenantEmailDomainRepository;
import ru.hbb.authmax.repository.TenantRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService {

    private final TenantRepository tenantRepository;
    private final TenantEmailDomainRepository emailDomainRepository;
    private final TenantCookieOriginRepository cookieOriginRepository;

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
                .authDelivery(req.getAuthDelivery() != null ? req.getAuthDelivery() : AuthDelivery.HEADER)
                .registrationMode(req.getRegistrationMode() != null
                        ? req.getRegistrationMode() : RegistrationMode.OPEN)
                .autoJoinByDomain(req.getAutoJoinByDomain() != null ? req.getAutoJoinByDomain() : false)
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
        if (req.getAuthDelivery() != null) t.setAuthDelivery(req.getAuthDelivery());
        if (req.getRegistrationMode() != null) t.setRegistrationMode(req.getRegistrationMode());
        if (req.getAutoJoinByDomain() != null) t.setAutoJoinByDomain(req.getAutoJoinByDomain());
        if (req.getAllowAvatars() != null) t.setAllowAvatars(req.getAllowAvatars());
        if (req.getJwtAccessTtlSeconds() != null) t.setJwtAccessTtlSeconds(req.getJwtAccessTtlSeconds());
        if (req.getJwtRefreshTtlSeconds() != null) t.setJwtRefreshTtlSeconds(req.getJwtRefreshTtlSeconds());
        if (req.getEmailVerificationTtlHours() != null) t.setEmailVerificationTtlHours(req.getEmailVerificationTtlHours());
        if (req.getPasswordResetTtlHours() != null) t.setPasswordResetTtlHours(req.getPasswordResetTtlHours());
        if (req.getMaxLoginAttempts() != null) t.setMaxLoginAttempts(req.getMaxLoginAttempts());
        if (req.getLockoutDurationMinutes() != null) t.setLockoutDurationMinutes(req.getLockoutDurationMinutes());
        return tenantRepository.save(t);
    }

    // ===== Email-domain allow-list =====

    @Transactional(readOnly = true)
    public List<TenantEmailDomain> listEmailDomains(Tenant tenant) {
        return emailDomainRepository.findByTenant(tenant);
    }

    @Transactional
    public TenantEmailDomain addEmailDomain(Tenant tenant, String rawDomain) {
        String domain = normalizeDomain(rawDomain);
        if (emailDomainRepository.existsByTenantAndDomain(tenant, domain)) {
            throw new AuthmaxException("Domain already in the allow-list",
                    "DOMAIN_ALREADY_EXISTS", HttpStatus.CONFLICT);
        }
        return emailDomainRepository.save(TenantEmailDomain.builder()
                .tenant(tenant).domain(domain).build());
    }

    @Transactional
    public void removeEmailDomain(Tenant tenant, Long id) {
        TenantEmailDomain entry = emailDomainRepository.findById(id)
                .filter(d -> d.getTenant().getId().equals(tenant.getId()))
                .orElseThrow(() -> new AuthmaxException("Domain not found",
                        "DOMAIN_NOT_FOUND", HttpStatus.NOT_FOUND));
        emailDomainRepository.delete(entry);
    }

    // ===== Cookie-origin allow-list =====

    @Transactional(readOnly = true)
    public List<TenantCookieOrigin> listCookieOrigins(Tenant tenant) {
        return cookieOriginRepository.findByTenant(tenant);
    }

    @Transactional
    public TenantCookieOrigin addCookieOrigin(Tenant tenant, String rawOrigin) {
        String origin = normalizeOrigin(rawOrigin);
        if (cookieOriginRepository.existsByTenantAndOrigin(tenant, origin)) {
            throw new AuthmaxException("Origin already in the allow-list",
                    "ORIGIN_ALREADY_EXISTS", HttpStatus.CONFLICT);
        }
        return cookieOriginRepository.save(TenantCookieOrigin.builder()
                .tenant(tenant).origin(origin).build());
    }

    @Transactional
    public void removeCookieOrigin(Tenant tenant, Long id) {
        TenantCookieOrigin entry = cookieOriginRepository.findById(id)
                .filter(o -> o.getTenant().getId().equals(tenant.getId()))
                .orElseThrow(() -> new AuthmaxException("Origin not found",
                        "ORIGIN_NOT_FOUND", HttpStatus.NOT_FOUND));
        cookieOriginRepository.delete(entry);
    }

    private String normalizeDomain(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AuthmaxException("Domain must not be blank", "INVALID_DOMAIN", HttpStatus.BAD_REQUEST);
        }
        String d = raw.trim().toLowerCase();
        if (d.startsWith("@")) {
            d = d.substring(1);
        }
        if (d.isBlank() || d.contains("/") || !d.contains(".")) {
            throw new AuthmaxException("Invalid email domain: " + raw, "INVALID_DOMAIN", HttpStatus.BAD_REQUEST);
        }
        return d;
    }

    private String normalizeOrigin(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AuthmaxException("Origin must not be blank", "INVALID_ORIGIN", HttpStatus.BAD_REQUEST);
        }
        String o = raw.trim();
        if (o.endsWith("/")) {
            o = o.substring(0, o.length() - 1);
        }
        if (!o.startsWith("http://") && !o.startsWith("https://")) {
            throw new AuthmaxException("Origin must include scheme, e.g. https://app.company.com: " + raw,
                    "INVALID_ORIGIN", HttpStatus.BAD_REQUEST);
        }
        return o;
    }
}
