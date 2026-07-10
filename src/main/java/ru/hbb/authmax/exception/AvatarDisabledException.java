package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** Avatar feature is disabled for the current tenant. */
public class AvatarDisabledException extends AuthmaxException {
    public AvatarDisabledException(String message) {
        super(message, "AVATAR_DISABLED", HttpStatus.FORBIDDEN);
    }
}
