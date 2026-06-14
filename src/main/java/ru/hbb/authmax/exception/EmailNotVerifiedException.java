package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when user attempts to login but email is not verified
 */
public class EmailNotVerifiedException extends AuthmaxException {

    public EmailNotVerifiedException(String message) {
        super(message, "EMAIL_NOT_VERIFIED", HttpStatus.FORBIDDEN);
    }

    public EmailNotVerifiedException() {
        super("Email address not verified. Please verify your email before logging in.",
              "EMAIL_NOT_VERIFIED", HttpStatus.FORBIDDEN);
    }
}
