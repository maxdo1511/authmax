package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** Uploaded avatar exceeds the configured max file size. */
public class AvatarTooLargeException extends AuthmaxException {
    public AvatarTooLargeException(String message) {
        super(message, "AVATAR_TOO_LARGE", HttpStatus.PAYLOAD_TOO_LARGE);
    }
}
