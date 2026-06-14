package ru.hbb.authmax.service.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.TokenProperties;
import ru.hbb.authmax.entity.PasswordResetToken;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.repository.PasswordResetTokenRepository;
import ru.hbb.authmax.repository.RefreshTokenRepository;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;
import ru.hbb.authmax.service.auth.PasswordService;
import ru.hbb.authmax.service.outbox.OutboxEventTypes;
import ru.hbb.authmax.service.outbox.OutboxService;
import ru.hbb.authmax.util.TokenGenerator;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OutboxService outboxService;
    private final PasswordService passwordService;
    private final TokenProperties tokenProperties;

    /**
     * Always succeeds publicly to avoid leaking which addresses exist; internally we silently
     * skip when no active user is found.
     */
    @Transactional
    public void requestReset(String email, String tenantKey) {
        var tenantOpt = tenantRepository.findActiveByTenantKey(tenantKey);
        if (tenantOpt.isEmpty()) {
            log.debug("Password reset requested for unknown tenant={}", tenantKey);
            return;
        }
        Tenant tenant = tenantOpt.get();
        var userOpt = userRepository.findActiveByEmail(email);
        if (userOpt.isEmpty()) {
            log.debug("Password reset requested for unknown email tenant={}", tenantKey);
            return;
        }
        User user = userOpt.get();

        int ttlHours = tenant.getPasswordResetTtlHours() != null ? tenant.getPasswordResetTtlHours() : 2;
        tokenRepository.invalidateAllForUser(user.getId(), LocalDateTime.now());

        String tokenValue = TokenGenerator.urlSafe(tokenProperties.getPasswordResetBytes());
        PasswordResetToken token = PasswordResetToken.builder()
                .token(tokenValue)
                .user(user)
                .expiresAt(LocalDateTime.now().plusHours(ttlHours))
                .isUsed(false)
                .build();
        tokenRepository.save(token);

        outboxService.publish("USER", user.getUid().toString(),
                OutboxEventTypes.PASSWORD_RESET_REQUESTED,
                Map.of(
                        "email", user.getEmail(),
                        "name", user.getFullName(),
                        "token", tokenValue,
                        "ttl_hours", String.valueOf(ttlHours)
                ));
    }

    @Transactional
    public void reset(String tokenValue, String newPassword) {
        PasswordResetToken token = tokenRepository.findByToken(tokenValue)
                .orElseThrow(() -> new AuthmaxException("Invalid reset token",
                        "INVALID_TOKEN", HttpStatus.BAD_REQUEST));
        if (!token.isValid()) {
            throw new AuthmaxException("Reset token is expired or already used",
                    "TOKEN_EXPIRED", HttpStatus.BAD_REQUEST);
        }
        if (!passwordService.isPasswordStrong(newPassword)) {
            throw new AuthmaxException(
                    "Password must be at least 8 characters and contain letters and numbers",
                    "WEAK_PASSWORD", HttpStatus.BAD_REQUEST);
        }
        User user = token.getUser();
        user.setPasswordHash(passwordService.hashPassword(newPassword));
        userRepository.save(user);
        token.markUsed();
        tokenRepository.save(token);
        // Revoke all refresh tokens — force re-login on every device.
        refreshTokenRepository.revokeAllByUserId(user.getId(), LocalDateTime.now());
        log.info("Password reset completed for user={}", user.getUid());
    }
}
