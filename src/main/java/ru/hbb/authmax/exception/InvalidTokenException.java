package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when a token is invalid or expired
 */
public class InvalidTokenException extends AuthmaxException {

    public InvalidTokenException(String message) {
        super(message, "INVALID_TOKEN", HttpStatus.UNAUTHORIZED);
    }

    public InvalidTokenException(String message, Throwable cause) {
        super(message, "INVALID_TOKEN", HttpStatus.UNAUTHORIZED, cause);
    }
}
