package ru.hbb.authmax.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Exception thrown when rate limit is exceeded
 */
@Getter
public class RateLimitExceededException extends AuthmaxException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(String message, long retryAfterSeconds) {
        super(message, "RATE_LIMIT_EXCEEDED", HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public RateLimitExceededException(long retryAfterSeconds) {
        super("Too many requests. Please try again later.", "RATE_LIMIT_EXCEEDED", HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public static RateLimitExceededException forLogin(long retryAfterSeconds) {
        return new RateLimitExceededException(
                "Too many failed login attempts. Try again later.", retryAfterSeconds);
    }
}
