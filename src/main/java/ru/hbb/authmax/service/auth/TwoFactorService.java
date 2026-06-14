package ru.hbb.authmax.service.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.TokenProperties;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.TwoFactorToken;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.repository.TwoFactorTokenRepository;
import ru.hbb.authmax.service.outbox.OutboxEventTypes;
import ru.hbb.authmax.service.outbox.OutboxService;
import ru.hbb.authmax.util.TokenGenerator;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class TwoFactorService {

    private final TwoFactorTokenRepository repository;
    private final OutboxService outboxService;
    private final TokenProperties tokenProperties;

    /**
     * Create a fresh email-based 2FA challenge for the user/tenant and enqueue the email.
     * Returns the public challengeId that the client will pass back at step 2.
     */
    @Transactional
    public String issueChallenge(User user, Tenant tenant) {
        repository.invalidateAllForUser(user.getId(), LocalDateTime.now());

        String challengeId = TwoFactorToken.generateChallengeId();
        String code = TokenGenerator.numericCode(tokenProperties.getTwoFactorCodeDigits());

        TwoFactorToken token = TwoFactorToken.builder()
                .user(user)
                .tenant(tenant)
                .challengeId(challengeId)
                .code(code)
                .expiresAt(LocalDateTime.now().plusMinutes(tokenProperties.getTwoFactorTtlMinutes()))
                .isVerified(false)
                .build();
        repository.save(token);

        outboxService.publish("USER", user.getUid().toString(),
                OutboxEventTypes.TWO_FACTOR_CODE_REQUESTED,
                Map.of(
                        "email", user.getEmail(),
                        "name", user.getFullName(),
                        "code", code,
                        "ttl_minutes", String.valueOf(tokenProperties.getTwoFactorTtlMinutes())
                ));

        log.info("Issued 2FA challenge user={} tenant={}", user.getUid(), tenant.getTenantKey());
        return challengeId;
    }

    @Transactional
    public TwoFactorToken verify(String challengeId, String code) {
        TwoFactorToken token = repository.findByChallengeId(challengeId)
                .orElseThrow(() -> new AuthmaxException("Invalid challenge", "INVALID_CHALLENGE",
                        HttpStatus.BAD_REQUEST));
        if (!token.isValid()) {
            throw new AuthmaxException("Challenge expired or already used", "CHALLENGE_EXPIRED",
                    HttpStatus.BAD_REQUEST);
        }
        if (!token.getCode().equals(code)) {
            throw new AuthmaxException("Invalid code", "INVALID_CODE", HttpStatus.BAD_REQUEST);
        }
        token.markVerified();
        repository.save(token);
        return token;
    }
}
