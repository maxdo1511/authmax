package ru.hbb.authmax.service.avatar;

import org.junit.jupiter.api.Test;
import ru.hbb.authmax.config.AvatarProperties;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class S3AvatarStorageServiceUrlTest {

    private S3AvatarStorageService service(AvatarProperties props) {
        // S3Client/S3Presigner are only needed by put/delete/presign; null is safe for PUBLIC url().
        return new S3AvatarStorageService(props, null, null);
    }

    @Test
    void publicUrlFromEndpointAndBucketWithCacheBust() {
        AvatarProperties props = new AvatarProperties();
        props.getS3().setBucket("am-avatars");
        LocalDateTime t = LocalDateTime.of(2026, 7, 9, 12, 0, 0);

        String url = service(props).url("avatars/abc.png", "image/png", t);

        assertThat(url).isEqualTo("https://storage.yandexcloud.net/am-avatars/avatars/abc.png?v=1783598400");
    }

    @Test
    void publicUrlPrefersPublicBaseUrl() {
        AvatarProperties props = new AvatarProperties();
        props.getS3().setBucket("am-avatars");
        props.getS3().setPublicBaseUrl("https://cdn.example.com");
        LocalDateTime t = LocalDateTime.of(2026, 7, 9, 12, 0, 0);

        String url = service(props).url("avatars/abc.png", "image/png", t);

        assertThat(url).isEqualTo("https://cdn.example.com/avatars/abc.png?v=1783598400");
    }
}
