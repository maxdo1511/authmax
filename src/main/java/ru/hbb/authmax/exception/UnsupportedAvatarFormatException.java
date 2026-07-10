package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** Uploaded avatar is not a recognized/allowed image format. */
public class UnsupportedAvatarFormatException extends AuthmaxException {
    public UnsupportedAvatarFormatException(String message) {
        super(message, "AVATAR_FORMAT_UNSUPPORTED", HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }
}
