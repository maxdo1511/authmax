package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown for authentication failures
 */
public class AuthenticationException extends AuthmaxException {

    public AuthenticationException(String message) {
        super(message, "AUTHENTICATION_FAILED", HttpStatus.UNAUTHORIZED);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(message, "AUTHENTICATION_FAILED", HttpStatus.UNAUTHORIZED, cause);
    }
}
