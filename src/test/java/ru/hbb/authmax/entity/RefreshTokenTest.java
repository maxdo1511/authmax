package ru.hbb.authmax.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RefreshToken Entity Tests")
class RefreshTokenTest {

    private User user;
    private Tenant tenant;
    private RefreshToken refreshToken;

    @BeforeEach
    void setUp() {
        user = User.builder()
            .email("test@example.com")
            .build();

        tenant = Tenant.builder()
            .tenantKey("test-app")
            .name("Test App")
            .build();

        refreshToken = RefreshToken.builder()
            .token("refresh_token_12345")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .deviceId("device_123")
            .userAgent("Mozilla/5.0")
            .ipAddress("192.168.1.1")
            .build();
    }

    @Test
    @DisplayName("Should create refresh token with default values")
    void shouldCreateRefreshTokenWithDefaultValues() {
        assertThat(refreshToken.getRevoked()).isFalse();
        assertThat(refreshToken.getRevokedAt()).isNull();
    }

    @Test
    @DisplayName("Should detect expired token")
    void shouldDetectExpiredToken() {
        RefreshToken expiredToken = RefreshToken.builder()
            .token("expired_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().minusDays(1))
            .build();

        assertThat(expiredToken.isExpired()).isTrue();
        assertThat(refreshToken.isExpired()).isFalse();
    }

    @Test
    @DisplayName("Should validate token as valid when not expired and not revoked")
    void shouldValidateTokenAsValidWhenNotExpiredAndNotRevoked() {
        assertThat(refreshToken.isValid()).isTrue();
    }

    @Test
    @DisplayName("Should validate token as invalid when expired")
    void shouldValidateTokenAsInvalidWhenExpired() {
        RefreshToken expiredToken = RefreshToken.builder()
            .token("expired_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().minusDays(1))
            .revoked(false)
            .build();

        assertThat(expiredToken.isValid()).isFalse();
    }

    @Test
    @DisplayName("Should validate token as invalid when revoked")
    void shouldValidateTokenAsInvalidWhenRevoked() {
        refreshToken.setRevoked(true);
        assertThat(refreshToken.isValid()).isFalse();
    }

    @Test
    @DisplayName("Should revoke token and set revoked timestamp")
    void shouldRevokeTokenAndSetRevokedTimestamp() {
        LocalDateTime beforeRevoke = LocalDateTime.now().minusSeconds(1);

        refreshToken.revoke();

        assertThat(refreshToken.getRevoked()).isTrue();
        assertThat(refreshToken.getRevokedAt()).isNotNull();
        assertThat(refreshToken.getRevokedAt()).isAfter(beforeRevoke);
    }

    @Test
    @DisplayName("Should track device information")
    void shouldTrackDeviceInformation() {
        assertThat(refreshToken.getDeviceId()).isEqualTo("device_123");
        assertThat(refreshToken.getUserAgent()).isEqualTo("Mozilla/5.0");
        assertThat(refreshToken.getIpAddress()).isEqualTo("192.168.1.1");
    }
}
