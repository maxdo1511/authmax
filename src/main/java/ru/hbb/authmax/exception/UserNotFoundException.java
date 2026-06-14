package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when a user is not found
 */
public class UserNotFoundException extends AuthmaxException {

    public UserNotFoundException(String message) {
        super(message, "USER_NOT_FOUND", HttpStatus.NOT_FOUND);
    }

    public UserNotFoundException(Long userId) {
        super("User not found with ID: " + userId, "USER_NOT_FOUND", HttpStatus.NOT_FOUND);
    }

    public UserNotFoundException(String email, String tenantKey) {
        super(String.format("User not found with email '%s' for tenant '%s'", email, tenantKey),
              "USER_NOT_FOUND", HttpStatus.NOT_FOUND);
    }
}
