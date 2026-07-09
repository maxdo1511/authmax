package ru.hbb.authmax.repository;

import org.junit.jupiter.api.Test;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarColumnsRepositoryTest extends BaseIntegrationTest {

    @Test
    void persistsUserAvatarColumns() {
        User u = User.builder()
                .uid(UUID.randomUUID())
                .email("avatar-user@example.com")
                .avatarKey("avatars/abc.png")
                .avatarContentType("image/png")
                .avatarUpdatedAt(LocalDateTime.now())
                .build();
        User saved = userRepository.saveAndFlush(u);

        User loaded = userRepository.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getAvatarKey()).isEqualTo("avatars/abc.png");
        assertThat(loaded.getAvatarContentType()).isEqualTo("image/png");
        assertThat(loaded.getAvatarUpdatedAt()).isNotNull();
    }

    @Test
    void tenantAllowAvatarsDefaultsToNull() {
        Tenant t = tenantRepository.findByTenantKey("default").orElseThrow();
        assertThat(t.getAllowAvatars()).isNull();
    }
}
