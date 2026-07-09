package ru.hbb.authmax.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarPropertiesTest {

    @Test
    void defaultsAreSafeAndDisabled() {
        AvatarProperties p = new AvatarProperties();
        assertThat(p.isEnabled()).isFalse();
        assertThat(p.getMaxFileSizeBytes()).isEqualTo(5_242_880L);
        assertThat(p.getAllowedFormats()).containsExactly("png", "jpeg");
        assertThat(p.getS3().getAccessMode()).isEqualTo(AvatarProperties.AccessMode.PUBLIC);
        assertThat(p.getS3().getEndpoint()).isEqualTo("https://storage.yandexcloud.net");
        assertThat(p.getS3().getRegion()).isEqualTo("ru-central1");
        assertThat(p.getS3().getPresignTtlSeconds()).isEqualTo(3600L);
        assertThat(p.getCrop().isEnabled()).isTrue();
        assertThat(p.getCrop().getWidth()).isEqualTo(512);
        assertThat(p.getCrop().getHeight()).isEqualTo(512);
        assertThat(p.getCrop().getOutputFormat()).isEqualTo("png");
    }
}
