package ru.hbb.authmax.service.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.entity.LoginAttempt;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.exception.RateLimitExceededException;
import ru.hbb.authmax.repository.LoginAttemptRepository;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoginRateLimiter {

    private final LoginAttemptRepository attemptRepository;

    /**
     * Throws {@link RateLimitExceededException} when failed-attempt threshold is reached for the
     * (email, tenant) pair within the tenant's lockout window.
     */
    public void enforce(String email, Tenant tenant) {
        int maxAttempts = tenant.getMaxLoginAttempts() != null ? tenant.getMaxLoginAttempts() : 5;
        int lockoutMinutes = tenant.getLockoutDurationMinutes() != null
                ? tenant.getLockoutDurationMinutes() : 30;

        LocalDateTime since = LocalDateTime.now().minusMinutes(lockoutMinutes);
        long failures = attemptRepository.countRecentFailures(email, tenant.getId(), since);
        if (failures >= maxAttempts) {
            log.warn("Login rate limit hit for email={} tenant={} failures={}",
                    email, tenant.getTenantKey(), failures);
            throw RateLimitExceededException.forLogin(lockoutMinutes * 60);
        }
    }

    @Transactional
    public void recordSuccess(String email, Tenant tenant, String ip) {
        attemptRepository.save(LoginAttempt.builder()
                .email(email)
                .tenant(tenant)
                .ipAddress(ip)
                .success(true)
                .build());
    }

    @Transactional
    public void recordFailure(String email, Tenant tenant, String ip, String reason) {
        attemptRepository.save(LoginAttempt.builder()
                .email(email)
                .tenant(tenant)
                .ipAddress(ip)
                .success(false)
                .failureReason(reason)
                .build());
    }
}
