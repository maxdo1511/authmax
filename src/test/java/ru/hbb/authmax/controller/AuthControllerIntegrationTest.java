package ru.hbb.authmax.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.hbb.authmax.dto.request.auth.LoginRequest;
import ru.hbb.authmax.dto.request.auth.LogoutRequest;
import ru.hbb.authmax.dto.request.auth.RefreshTokenRequest;
import ru.hbb.authmax.dto.request.auth.RegisterRequest;
import ru.hbb.authmax.entity.*;
import ru.hbb.authmax.integration.BaseIntegrationTest;
import ru.hbb.authmax.repository.*;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@DisplayName("AuthController Integration Tests")
class AuthControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserTenantRepository userTenantRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    private Tenant testTenant;
    private User testUser;
    private UserTenant testUserTenant;

    @BeforeEach
    void setUp() {
        // Get the default tenant seeded by migration
        testTenant = tenantRepository.findByTenantKey("default")
                .orElseThrow(() -> new RuntimeException("Default tenant not found"));
    }

    // ========== REGISTER TESTS ==========

    @Test
    @DisplayName("Should register new user successfully")
    void shouldRegisterNewUserSuccessfully() throws Exception {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("default")
                .email("newuser@example.com")
                .password("SecurePass123")
                .firstName("New")
                .lastName("User")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("newuser@example.com"))
                .andExpect(jsonPath("$.data.emailVerificationRequired").value(true))
                .andExpect(jsonPath("$.data.userId").exists());
    }

    @Test
    @DisplayName("Should return 400 for invalid registration request")
    void shouldReturn400ForInvalidRegistrationRequest() throws Exception {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("default")
                .email("invalid-email") // Invalid email format
                .password("weak") // Weak password
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Should return 409 when email already exists")
    void shouldReturn409WhenEmailAlreadyExists() throws Exception {
        // Arrange - create existing user
        User existingUser = User.builder()
                .email("existing@example.com")
                .passwordHash("$2a$12$hashed")
                .firstName("Existing")
                .lastName("User")
                .emailVerified(true)
                .isActive(true)
                .build();
        userRepository.save(existingUser);

        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("default")
                .email("existing@example.com")
                .password("SecurePass123")
                .firstName("New")
                .lastName("User")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    @DisplayName("Should return 404 when tenant not found")
    void shouldReturn404WhenTenantNotFound() throws Exception {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("non-existent-tenant")
                .email("test@example.com")
                .password("SecurePass123")
                .firstName("Test")
                .lastName("User")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("TENANT_NOT_FOUND"));
    }

    // ========== LOGIN TESTS ==========

    @Test
    @DisplayName("Should login successfully and return tokens")
    void shouldLoginSuccessfullyAndReturnTokens() throws Exception {
        // Arrange - create verified user
        User user = User.builder()
                .email("login@example.com")
                .passwordHash("$2a$12$0JJt4xCPGxdpWgWlpAUC0.eG8OqWBK9GqGKL2Pq7WXK0KqCQzXqSu") // "SecurePass123"
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .isActive(true)
                .build();
        user = userRepository.save(user);

        UserTenant userTenant = UserTenant.builder()
                .user(user)
                .tenant(testTenant)
                .role(UserRole.USER)
                .isActive(true)
                .build();
        userTenantRepository.save(userTenant);

        LoginRequest request = LoginRequest.builder()
                .tenantKey("default")
                .email("login@example.com")
                .password("SecurePass123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andExpect(jsonPath("$.data.refreshToken").exists())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.user.email").value("login@example.com"))
                .andExpect(jsonPath("$.data.user.uid").exists())
                .andExpect(jsonPath("$.data.user.emailVerified").value(true))
                .andExpect(jsonPath("$.data.user.tenantKey").value("default"))
                .andExpect(jsonPath("$.data.user.role").value("USER"));
    }

    @Test
    @DisplayName("Should return 401 for invalid credentials")
    void shouldReturn401ForInvalidCredentials() throws Exception {
        // Arrange - create user with different password
        User user = User.builder()
                .email("test@example.com")
                .passwordHash("$2a$12$differenthash")
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .isActive(true)
                .build();
        userRepository.save(user);

        LoginRequest request = LoginRequest.builder()
                .tenantKey("default")
                .email("test@example.com")
                .password("WrongPassword")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTHENTICATION_FAILED"));
    }

    @Test
    @DisplayName("Should return 403 when email not verified")
    void shouldReturn403WhenEmailNotVerified() throws Exception {
        // Arrange - create unverified user
        User unverifiedUser = User.builder()
                .email("unverified@example.com")
                .passwordHash("$2a$12$0JJt4xCPGxdpWgWlpAUC0.eG8OqWBK9GqGKL2Pq7WXK0KqCQzXqSu")
                .firstName("Test")
                .lastName("User")
                .emailVerified(false)
                .isActive(true)
                .build();
        unverifiedUser = userRepository.save(unverifiedUser);

        UserTenant userTenant = UserTenant.builder()
                .user(unverifiedUser)
                .tenant(testTenant)
                .role(UserRole.USER)
                .isActive(true)
                .build();
        userTenantRepository.save(userTenant);

        LoginRequest request = LoginRequest.builder()
                .tenantKey("default")
                .email("unverified@example.com")
                .password("SecurePass123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("EMAIL_NOT_VERIFIED"));
    }

    // ========== REFRESH TESTS ==========

    @Test
    @DisplayName("Should refresh access token successfully")
    void shouldRefreshAccessTokenSuccessfully() throws Exception {
        // Arrange - create user with refresh token
        User user = User.builder()
                .email("test@example.com")
                .passwordHash("$2a$12$hashed")
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .isActive(true)
                .build();
        user = userRepository.save(user);

        UserTenant userTenant = UserTenant.builder()
                .user(user)
                .tenant(testTenant)
                .role(UserRole.USER)
                .isActive(true)
                .build();
        userTenantRepository.save(userTenant);

        RefreshToken refreshToken = RefreshToken.builder()
                .token("valid_refresh_token_123")
                .user(user)
                .tenant(testTenant)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("valid_refresh_token_123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andExpect(jsonPath("$.data.refreshToken").value("valid_refresh_token_123"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"));
    }

    @Test
    @DisplayName("Should return 401 for invalid refresh token")
    void shouldReturn401ForInvalidRefreshToken() throws Exception {
        // Arrange
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("invalid_token")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    // ========== LOGOUT TESTS ==========

    @Test
    @DisplayName("Should logout successfully")
    void shouldLogoutSuccessfully() throws Exception {
        // Arrange - create user with refresh token
        User user = User.builder()
                .email("test@example.com")
                .passwordHash("$2a$12$hashed")
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .isActive(true)
                .build();
        user = userRepository.save(user);

        RefreshToken refreshToken = RefreshToken.builder()
                .token("logout_token_123")
                .user(user)
                .tenant(testTenant)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        LogoutRequest request = LogoutRequest.builder()
                .refreshToken("logout_token_123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Logged out successfully"));

        // Verify token was revoked
        RefreshToken revokedToken = refreshTokenRepository.findByToken("logout_token_123").orElseThrow();
        assertThat(revokedToken.getRevoked()).isTrue();
    }

    @Test
    @DisplayName("Should handle logout with non-existent token gracefully")
    void shouldHandleLogoutWithNonExistentTokenGracefully() throws Exception {
        // Arrange
        LogoutRequest request = LogoutRequest.builder()
                .refreshToken("non_existent_token")
                .build();

        // Act & Assert - should still return 200
        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
