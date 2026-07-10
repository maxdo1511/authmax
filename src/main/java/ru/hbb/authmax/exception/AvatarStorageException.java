package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/** S3 storage operation (put/delete) failed. */
public class AvatarStorageException extends AuthmaxException {
    public AvatarStorageException(String message, Throwable cause) {
        super(message, "AVATAR_STORAGE_ERROR", HttpStatus.BAD_GATEWAY, cause);
    }
}
