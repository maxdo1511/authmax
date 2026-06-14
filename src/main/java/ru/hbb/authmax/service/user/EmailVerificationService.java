package ru.hbb.authmax.service.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.TokenProperties;
import ru.hbb.authmax.entity.EmailVerificationToken;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.exception.TenantNotFoundException;
import ru.hbb.authmax.exception.UserNotFoundException;
import ru.hbb.authmax.repository.EmailVerificationTokenRepository;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;
import ru.hbb.authmax.service.outbox.OutboxEventTypes;
import ru.hbb.authmax.service.outbox.OutboxService;
import ru.hbb.authmax.util.TokenGenerator;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailVerificationService {

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final OutboxService outboxService;
    private final TokenProperties tokenProperties;

    @Transactional
    public void issueAndEnqueue(User user, Tenant tenant) {
        int ttlHours = tenant.getEmailVerificationTtlHours() != null
                ? tenant.getEmailVerificationTtlHours() : 24;

        tokenRepository.invalidateAllForUser(user.getId(), LocalDateTime.now());

        String tokenValue = TokenGenerator.urlSafe(tokenProperties.getVerificationBytes());
        EmailVerificationToken token = EmailVerificationToken.builder()
                .token(tokenValue)
                .user(user)
                .email(user.getEmail())
                .tenant(tenant)
                .expiresAt(LocalDateTime.now().plusHours(ttlHours))
                .isUsed(false)
                .build();
        tokenRepository.save(token);

        outboxService.publish("USER", user.getUid().toString(),
                OutboxEventTypes.EMAIL_VERIFICATION_REQUESTED,
                Map.of(
                        "email", user.getEmail(),
                        "name", user.getFullName(),
                        "token", tokenValue,
                        "ttl_hours", String.valueOf(ttlHours)
                ));
    }

    @Transactional
    public void verify(String tokenValue) {
        EmailVerificationToken token = tokenRepository.findByToken(tokenValue)
                .orElseThrow(() -> new AuthmaxException("Invalid verification token",
                        "INVALID_TOKEN", HttpStatus.BAD_REQUEST));
        if (!token.isValid()) {
            throw new AuthmaxException("Verification token is expired or already used",
                    "TOKEN_EXPIRED", HttpStatus.BAD_REQUEST);
        }
        User user = token.getUser();
        if (!user.getEmail().equals(token.getEmail())) {
            // Email changed since the token was issued — token tied to old address.
            throw new AuthmaxException("Token does not match current email",
                    "EMAIL_MISMATCH", HttpStatus.BAD_REQUEST);
        }
        user.setEmailVerified(true);
        token.markUsed();
        userRepository.save(user);
        tokenRepository.save(token);
        log.info("Email verified for user={}", user.getUid());
    }

    @Transactional
    public void resend(String email, String tenantKey) {
        Tenant tenant = tenantRepository.findActiveByTenantKey(tenantKey)
                .orElseThrow(() -> TenantNotFoundException.byKey(tenantKey));
        User user = userRepository.findActiveByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new AuthmaxException("Email is already verified",
                    "ALREADY_VERIFIED", HttpStatus.BAD_REQUEST);
        }
        issueAndEnqueue(user, tenant);
    }
}
