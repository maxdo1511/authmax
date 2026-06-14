package ru.hbb.authmax.service.auth;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import ru.hbb.authmax.config.JwtConfig;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.UserRole;
import ru.hbb.authmax.entity.UserTenant;
import ru.hbb.authmax.exception.InvalidTokenException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("JwtService Tests")
class JwtServiceTest {

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtConfig jwtConfig;

    private User testUser;
    private Tenant testTenant;
    private UserTenant testUserTenant;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .uid(UUID.randomUUID())
                .email("test@example.com")
                .firstName("Test")
                .lastName("User")
                .build();

        testTenant = Tenant.builder()
                .id(1L)
                .tenantKey("test-tenant")
                .name("Test Tenant")
                .build();

        testUserTenant = UserTenant.builder()
                .user(testUser)
                .tenant(testTenant)
                .role(UserRole.USER)
                .build();
    }

    @Test
    @DisplayName("Should generate valid access token")
    void shouldGenerateValidAccessToken() {
        // Act
        String token = jwtService.generateAccessToken(testUser, testUserTenant);

        // Assert
        assertThat(token).isNotNull();
        assertThat(token).isNotEmpty();
        assertThat(token.split("\\.")).hasSize(3); // JWT has 3 parts
    }

    @Test
    @DisplayName("Should generate refresh token")
    void shouldGenerateRefreshToken() {
        // Act
        String refreshToken = jwtService.generateRefreshToken();

        // Assert
        assertThat(refreshToken).isNotNull();
        assertThat(refreshToken).hasSize(64); // 2 UUIDs without dashes = 64 chars
        assertThat(refreshToken).matches("^[a-f0-9]{64}$");
    }

    @Test
    @DisplayName("Should validate token and extract claims")
    void shouldValidateTokenAndExtractClaims() {
        // Arrange
        String token = jwtService.generateAccessToken(testUser, testUserTenant);

        // Act
        Claims claims = jwtService.validateToken(token);

        // Assert
        assertThat(claims).isNotNull();
        assertThat(claims.getSubject()).isEqualTo(testUser.getUid().toString());
        assertThat(claims.get("email")).isEqualTo(testUser.getEmail());
        assertThat(claims.get("tenant")).isEqualTo(testTenant.getTenantKey());
        assertThat(claims.get("role")).isEqualTo(UserRole.USER.name());
        assertThat(claims.getIssuer()).isEqualTo("authmax-service");
    }

    @Test
    @DisplayName("Should extract user UID from token")
    void shouldExtractUserUidFromToken() {
        // Arrange
        String token = jwtService.generateAccessToken(testUser, testUserTenant);

        // Act
        String userUid = jwtService.extractUserUid(token);

        // Assert
        assertThat(userUid).isEqualTo(testUser.getUid().toString());
    }

    @Test
    @DisplayName("Should extract email from token")
    void shouldExtractEmailFromToken() {
        // Arrange
        String token = jwtService.generateAccessToken(testUser, testUserTenant);

        // Act
        String email = jwtService.extractEmail(token);

        // Assert
        assertThat(email).isEqualTo(testUser.getEmail());
    }

    @Test
    @DisplayName("Should extract tenant key from token")
    void shouldExtractTenantKeyFromToken() {
        // Arrange
        String token = jwtService.generateAccessToken(testUser, testUserTenant);

        // Act
        String tenantKey = jwtService.extractTenantKey(token);

        // Assert
        assertThat(tenantKey).isEqualTo(testTenant.getTenantKey());
    }

    @Test
    @DisplayName("Should extract role from token")
    void shouldExtractRoleFromToken() {
        // Arrange
        String token = jwtService.generateAccessToken(testUser, testUserTenant);

        // Act
        String role = jwtService.extractRole(token);

        // Assert
        assertThat(role).isEqualTo(UserRole.USER.name());
    }

    @Test
    @DisplayName("Should throw exception for invalid token")
    void shouldThrowExceptionForInvalidToken() {
        // Arrange
        String invalidToken = "invalid.token.here";

        // Act & Assert
        assertThatThrownBy(() -> jwtService.validateToken(invalidToken))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Invalid or expired token");
    }

    @Test
    @DisplayName("Should throw exception for malformed token")
    void shouldThrowExceptionForMalformedToken() {
        // Arrange
        String malformedToken = "not-a-valid-jwt";

        // Act & Assert
        assertThatThrownBy(() -> jwtService.validateToken(malformedToken))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    @DisplayName("Should detect that valid token is not expired")
    void shouldDetectValidTokenIsNotExpired() {
        // Arrange
        String token = jwtService.generateAccessToken(testUser, testUserTenant);

        // Act
        boolean expired = jwtService.isTokenExpired(token);

        // Assert
        assertThat(expired).isFalse();
    }

    @Test
    @DisplayName("Should detect invalid token as expired")
    void shouldDetectInvalidTokenAsExpired() {
        // Arrange
        String invalidToken = "invalid.token.here";

        // Act
        boolean expired = jwtService.isTokenExpired(invalidToken);

        // Assert
        assertThat(expired).isTrue();
    }
}
