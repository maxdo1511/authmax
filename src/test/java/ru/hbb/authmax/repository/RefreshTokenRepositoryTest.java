package ru.hbb.authmax.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.hbb.authmax.entity.RefreshToken;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RefreshTokenRepository Integration Tests")
class RefreshTokenRepositoryTest extends BaseIntegrationTest {

    private User user;
    private Tenant tenant;

    @BeforeEach
    void setUpTestData() {
        user = User.builder()
            .email("test@example.com")
            .build();
        user = userRepository.save(user);

        tenant = Tenant.builder()
            .tenantKey("test-app")
            .name("Test App")
            .build();
        tenant = tenantRepository.save(tenant);
    }

    @Test
    @DisplayName("Should save and find refresh token")
    void shouldSaveAndFindRefreshToken() {
        RefreshToken token = RefreshToken.builder()
            .token("refresh_token_12345")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .deviceId("device_123")
            .userAgent("Mozilla/5.0")
            .ipAddress("192.168.1.1")
            .build();

        token = refreshTokenRepository.save(token);

        Optional<RefreshToken> found = refreshTokenRepository.findByToken("refresh_token_12345");

        assertThat(found).isPresent();
        assertThat(found.get().getToken()).isEqualTo("refresh_token_12345");
        assertThat(found.get().getDeviceId()).isEqualTo("device_123");
    }

    @Test
    @DisplayName("Should find valid refresh token")
    void shouldFindValidRefreshToken() {
        RefreshToken validToken = RefreshToken.builder()
            .token("valid_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .revoked(false)
            .build();
        refreshTokenRepository.save(validToken);

        RefreshToken expiredToken = RefreshToken.builder()
            .token("expired_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().minusDays(1))
            .revoked(false)
            .build();
        refreshTokenRepository.save(expiredToken);

        RefreshToken revokedToken = RefreshToken.builder()
            .token("revoked_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .revoked(true)
            .build();
        refreshTokenRepository.save(revokedToken);

        Optional<RefreshToken> foundValid = refreshTokenRepository.findValidByToken(
            "valid_token", LocalDateTime.now()
        );
        Optional<RefreshToken> foundExpired = refreshTokenRepository.findValidByToken(
            "expired_token", LocalDateTime.now()
        );
        Optional<RefreshToken> foundRevoked = refreshTokenRepository.findValidByToken(
            "revoked_token", LocalDateTime.now()
        );

        assertThat(foundValid).isPresent();
        assertThat(foundExpired).isEmpty();
        assertThat(foundRevoked).isEmpty();
    }

    @Test
    @DisplayName("Should find all tokens for user")
    void shouldFindAllTokensForUser() {
        RefreshToken token1 = RefreshToken.builder()
            .token("token_1")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .build();
        refreshTokenRepository.save(token1);

        RefreshToken token2 = RefreshToken.builder()
            .token("token_2")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .build();
        refreshTokenRepository.save(token2);

        List<RefreshToken> tokens = refreshTokenRepository.findAllByUserId(user.getId());

        assertThat(tokens).hasSize(2);
    }

    @Test
    @DisplayName("Should find all valid tokens for user")
    void shouldFindAllValidTokensForUser() {
        RefreshToken validToken = RefreshToken.builder()
            .token("valid_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .revoked(false)
            .build();
        refreshTokenRepository.save(validToken);

        RefreshToken expiredToken = RefreshToken.builder()
            .token("expired_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().minusDays(1))
            .revoked(false)
            .build();
        refreshTokenRepository.save(expiredToken);

        List<RefreshToken> validTokens = refreshTokenRepository.findAllValidByUserId(
            user.getId(), LocalDateTime.now()
        );

        assertThat(validTokens).hasSize(1);
        assertThat(validTokens.get(0).getToken()).isEqualTo("valid_token");
    }

    @Test
    @DisplayName("Should find tokens for user and tenant")
    void shouldFindTokensForUserAndTenant() {
        Tenant anotherTenant = Tenant.builder()
            .tenantKey("another-app")
            .name("Another App")
            .build();
        anotherTenant = tenantRepository.save(anotherTenant);

        RefreshToken token1 = RefreshToken.builder()
            .token("token_tenant1")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .build();
        refreshTokenRepository.save(token1);

        RefreshToken token2 = RefreshToken.builder()
            .token("token_tenant2")
            .user(user)
            .tenant(anotherTenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .build();
        refreshTokenRepository.save(token2);

        List<RefreshToken> tokensForTenant1 = refreshTokenRepository.findAllByUserIdAndTenantId(
            user.getId(), tenant.getId()
        );

        assertThat(tokensForTenant1).hasSize(1);
        assertThat(tokensForTenant1.get(0).getToken()).isEqualTo("token_tenant1");
    }

    @Test
    @DisplayName("Should revoke all tokens for user")
    void shouldRevokeAllTokensForUser() {
        RefreshToken token1 = RefreshToken.builder()
            .token("token_1")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .revoked(false)
            .build();
        refreshTokenRepository.save(token1);

        RefreshToken token2 = RefreshToken.builder()
            .token("token_2")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .revoked(false)
            .build();
        refreshTokenRepository.save(token2);

        int revokedCount = refreshTokenRepository.revokeAllByUserId(user.getId(), LocalDateTime.now());

        assertThat(revokedCount).isEqualTo(2);

        List<RefreshToken> validTokens = refreshTokenRepository.findAllValidByUserId(
            user.getId(), LocalDateTime.now()
        );
        assertThat(validTokens).isEmpty();
    }

    @Test
    @DisplayName("Should revoke tokens for user and tenant")
    void shouldRevokeTokensForUserAndTenant() {
        Tenant anotherTenant = Tenant.builder()
            .tenantKey("another-app")
            .name("Another App")
            .build();
        anotherTenant = tenantRepository.save(anotherTenant);

        RefreshToken token1 = RefreshToken.builder()
            .token("token_tenant1")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .revoked(false)
            .build();
        refreshTokenRepository.save(token1);

        RefreshToken token2 = RefreshToken.builder()
            .token("token_tenant2")
            .user(user)
            .tenant(anotherTenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .revoked(false)
            .build();
        refreshTokenRepository.save(token2);

        int revokedCount = refreshTokenRepository.revokeAllByUserIdAndTenantId(
            user.getId(), tenant.getId(), LocalDateTime.now()
        );

        assertThat(revokedCount).isEqualTo(1);

        Optional<RefreshToken> token1After = refreshTokenRepository.findValidByToken("token_tenant1", LocalDateTime.now());
        Optional<RefreshToken> token2After = refreshTokenRepository.findValidByToken("token_tenant2", LocalDateTime.now());

        assertThat(token1After).isEmpty();
        assertThat(token2After).isPresent();
    }

    @Test
    @DisplayName("Should delete expired tokens")
    void shouldDeleteExpiredTokens() {
        RefreshToken validToken = RefreshToken.builder()
            .token("valid_token")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().plusDays(30))
            .build();
        refreshTokenRepository.save(validToken);

        RefreshToken expiredToken1 = RefreshToken.builder()
            .token("expired_token_1")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().minusDays(1))
            .build();
        refreshTokenRepository.save(expiredToken1);

        RefreshToken expiredToken2 = RefreshToken.builder()
            .token("expired_token_2")
            .user(user)
            .tenant(tenant)
            .expiresAt(LocalDateTime.now().minusDays(2))
            .build();
        refreshTokenRepository.save(expiredToken2);

        int deletedCount = refreshTokenRepository.deleteExpired(LocalDateTime.now());

        assertThat(deletedCount).isEqualTo(2);

        List<RefreshToken> remainingTokens = refreshTokenRepository.findAllByUserId(user.getId());
        assertThat(remainingTokens).hasSize(1);
        assertThat(remainingTokens.get(0).getToken()).isEqualTo("valid_token");
    }
}
