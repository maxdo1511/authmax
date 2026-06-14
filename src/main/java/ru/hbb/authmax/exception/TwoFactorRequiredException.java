package ru.hbb.authmax.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Exception thrown when 2FA is required
 */
@Getter
public class TwoFactorRequiredException extends AuthmaxException {

    private final String challengeId;

    public TwoFactorRequiredException(String challengeId) {
        super("Two-factor authentication required", "2FA_REQUIRED", HttpStatus.FORBIDDEN);
        this.challengeId = challengeId;
    }

    public TwoFactorRequiredException(String message, String challengeId) {
        super(message, "2FA_REQUIRED", HttpStatus.FORBIDDEN);
        this.challengeId = challengeId;
    }
}
