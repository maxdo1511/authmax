package ru.hbb.authmax.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarExceptionsTest {

    @Test
    void carryExpectedCodesAndStatuses() {
        assertThat(new AvatarDisabledException("x").getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(new AvatarDisabledException("x").getCode()).isEqualTo("AVATAR_DISABLED");
        assertThat(new AvatarTooLargeException("x").getHttpStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(new UnsupportedAvatarFormatException("x").getHttpStatus())
                .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(new AvatarStorageException("x", new RuntimeException()).getHttpStatus())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }
}
