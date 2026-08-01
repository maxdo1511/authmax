package ru.hbb.authmax.service.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.hbb.authmax.config.JwtConfig;
import ru.hbb.authmax.dto.request.auth.LoginRequest;
import ru.hbb.authmax.dto.request.auth.RegisterRequest;
import ru.hbb.authmax.dto.response.auth.AuthResponse;
import ru.hbb.authmax.dto.response.auth.RegisterResponse;
import ru.hbb.authmax.entity.*;
import ru.hbb.authmax.exception.*;
import ru.hbb.authmax.repository.*;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthenticationService Tests")
class AuthenticationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private UserTenantRepository userTenantRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private JwtConfig jwtConfig;

    @Mock
    private PasswordService passwordService;

    @Mock
    private ru.hbb.authmax.service.user.EmailVerificationService emailVerificationService;

    @Mock
    private LoginRateLimiter loginRateLimiter;

    @Mock
    private ru.hbb.authmax.service.audit.AuditService auditService;

    @Mock
    private TwoFactorService twoFactorService;

    @Mock
    private ru.hbb.authmax.service.tenant.RegistrationPolicyService registrationPolicyService;

    @Mock
    private ru.hbb.authmax.service.tenant.InvitationService invitationService;

    @InjectMocks
    private AuthenticationService authenticationService;

    private Tenant testTenant;
    private User testUser;
    private UserTenant testUserTenant;
    private RefreshToken testRefreshToken;

    @BeforeEach
    void setUp() {
        testTenant = Tenant.builder()
                .id(1L)
                .tenantKey("test-tenant")
                .name("Test Tenant")
                .isActive(true)
                .allowRegistration(true)
                .requireEmailVerification(true)
                .jwtAccessTtlSeconds(900)
                .jwtRefreshTtlSeconds(2592000)
                .build();

        testUser = User.builder()
                .id(1L)
                .uid(UUID.randomUUID())
                .email("test@example.com")
                .passwordHash("$2a$12$hashedpassword")
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .isActive(true)
                .isDeleted(false)
                .build();

        testUserTenant = UserTenant.builder()
                .id(1L)
                .user(testUser)
                .tenant(testTenant)
                .role(UserRole.USER)
                .isActive(true)
                .build();

        testRefreshToken = RefreshToken.builder()
                .id(1L)
                .token("refresh_token_abc123")
                .user(testUser)
                .tenant(testTenant)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .revoked(false)
                .build();
    }

    // ========== REGISTER TESTS ==========

    @Test
    @DisplayName("Should register new user successfully")
    void shouldRegisterNewUserSuccessfully() {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("test-tenant")
                .email("newuser@example.com")
                .password("SecurePass123")
                .firstName("New")
                .lastName("User")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(registrationPolicyService.effectiveMode(any())).thenReturn(RegistrationMode.OPEN);
        when(userRepository.existsByEmail("newuser@example.com")).thenReturn(false);
        when(passwordService.isPasswordStrong("SecurePass123")).thenReturn(true);
        when(passwordService.hashPassword("SecurePass123")).thenReturn("$2a$12$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(1L);
            user.setUid(UUID.randomUUID());
            return user;
        });
        when(userTenantRepository.save(any(UserTenant.class))).thenReturn(testUserTenant);

        // Act
        RegisterResponse response = authenticationService.register(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getEmail()).isEqualTo("newuser@example.com");
        assertThat(response.isEmailVerificationRequired()).isTrue();
        assertThat(response.getMessage()).contains("verify your email");

        verify(userRepository).save(any(User.class));
        verify(userTenantRepository).save(any(UserTenant.class));
    }

    @Test
    @DisplayName("Should throw exception when tenant not found")
    void shouldThrowExceptionWhenTenantNotFound() {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("non-existent")
                .email("test@example.com")
                .password("SecurePass123")
                .firstName("Test")
                .build();

        when(tenantRepository.findActiveByTenantKey("non-existent")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(TenantNotFoundException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw exception when registration is disabled")
    void shouldThrowExceptionWhenRegistrationIsDisabled() {
        // Arrange
        Tenant disabledTenant = Tenant.builder()
                .tenantKey("test-tenant")
                .allowRegistration(false)
                .build();

        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("test-tenant")
                .email("test@example.com")
                .password("SecurePass123")
                .firstName("Test")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(disabledTenant));
        when(registrationPolicyService.effectiveMode(any())).thenReturn(RegistrationMode.DISABLED);

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(AuthmaxException.class)
                .hasMessageContaining("Registration is disabled");
    }

    @Test
    @DisplayName("Should throw exception when email already exists")
    void shouldThrowExceptionWhenEmailAlreadyExists() {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("test-tenant")
                .email("existing@example.com")
                .password("SecurePass123")
                .firstName("Test")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(registrationPolicyService.effectiveMode(any())).thenReturn(RegistrationMode.OPEN);
        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(AuthmaxException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("Should throw exception when password is weak")
    void shouldThrowExceptionWhenPasswordIsWeak() {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .tenantKey("test-tenant")
                .email("test@example.com")
                .password("weak")
                .firstName("Test")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(registrationPolicyService.effectiveMode(any())).thenReturn(RegistrationMode.OPEN);
        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(passwordService.isPasswordStrong("weak")).thenReturn(false);

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(AuthmaxException.class)
                .hasMessageContaining("Password must be at least 8 characters");
    }

    // ========== LOGIN TESTS ==========

    @Test
    @DisplayName("Should login successfully")
    void shouldLoginSuccessfully() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .tenantKey("test-tenant")
                .email("test@example.com")
                .password("SecurePass123")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(userRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(testUser));
        when(passwordService.verifyPassword("SecurePass123", testUser.getPasswordHash())).thenReturn(true);
        when(userTenantRepository.findByUserAndTenantAndIsActiveTrue(testUser, testTenant))
                .thenReturn(Optional.of(testUserTenant));
        when(jwtService.generateAccessToken(testUser, testUserTenant)).thenReturn("access_token");
        when(jwtService.generateRefreshToken()).thenReturn("refresh_token");
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(testRefreshToken);

        // Act
        AuthResponse response = authenticationService.login(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("access_token");
        assertThat(response.getRefreshToken()).isEqualTo("refresh_token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(900);
        assertThat(response.getUser().getEmail()).isEqualTo("test@example.com");

        verify(refreshTokenRepository).save(any(RefreshToken.class));
        verify(userTenantRepository).save(testUserTenant); // recordLogin
    }

    @Test
    @DisplayName("Login falls back to global app.jwt.access-ttl when tenant has no TTL override")
    void shouldUseGlobalTtlWhenTenantOverrideIsNull() {
        // Arrange: a tenant with no per-tenant TTL overrides
        Tenant noOverride = Tenant.builder()
                .id(1L)
                .tenantKey("test-tenant")
                .name("Test Tenant")
                .isActive(true)
                .requireEmailVerification(true)
                .jwtAccessTtlSeconds(null)
                .jwtRefreshTtlSeconds(null)
                .build();
        UserTenant ut = UserTenant.builder()
                .id(1L).user(testUser).tenant(noOverride).role(UserRole.USER).isActive(true).build();

        LoginRequest request = LoginRequest.builder()
                .tenantKey("test-tenant")
                .email("test@example.com")
                .password("SecurePass123")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(noOverride));
        when(userRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(testUser));
        when(passwordService.verifyPassword("SecurePass123", testUser.getPasswordHash())).thenReturn(true);
        when(userTenantRepository.findByUserAndTenantAndIsActiveTrue(testUser, noOverride))
                .thenReturn(Optional.of(ut));
        when(jwtService.generateAccessToken(testUser, ut)).thenReturn("access_token");
        when(jwtService.generateRefreshToken()).thenReturn("refresh_token");
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(testRefreshToken);
        when(jwtConfig.getAccessTtl()).thenReturn(1800);
        when(jwtConfig.getRefreshTtl()).thenReturn(604800);

        // Act
        AuthResponse response = authenticationService.login(request);

        // Assert: expiresIn reflects the global config, not the hard-coded 900
        assertThat(response.getExpiresIn()).isEqualTo(1800);
    }

    @Test
    @DisplayName("Should throw exception when tenant not found for login")
    void shouldThrowExceptionWhenTenantNotFoundForLogin() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .tenantKey("non-existent")
                .email("test@example.com")
                .password("SecurePass123")
                .build();

        when(tenantRepository.findActiveByTenantKey("non-existent")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(TenantNotFoundException.class);
    }

    @Test
    @DisplayName("Should throw exception when user not found")
    void shouldThrowExceptionWhenUserNotFound() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .tenantKey("test-tenant")
                .email("nonexistent@example.com")
                .password("SecurePass123")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(userRepository.findActiveByEmail("nonexistent@example.com")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(AuthenticationException.class)
                .hasMessageContaining("Invalid email or password");
    }

    @Test
    @DisplayName("Should throw exception when password is incorrect")
    void shouldThrowExceptionWhenPasswordIsIncorrect() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .tenantKey("test-tenant")
                .email("test@example.com")
                .password("WrongPassword")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(userRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(testUser));
        when(passwordService.verifyPassword("WrongPassword", testUser.getPasswordHash())).thenReturn(false);

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(AuthenticationException.class)
                .hasMessageContaining("Invalid email or password");
    }

    @Test
    @DisplayName("Should throw exception when user doesn't have access to tenant")
    void shouldThrowExceptionWhenUserDoesNotHaveAccessToTenant() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .tenantKey("test-tenant")
                .email("test@example.com")
                .password("SecurePass123")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(userRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(testUser));
        when(passwordService.verifyPassword("SecurePass123", testUser.getPasswordHash())).thenReturn(true);
        when(userTenantRepository.findByUserAndTenantAndIsActiveTrue(testUser, testTenant))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(AuthenticationException.class)
                .hasMessageContaining("does not have access to this tenant");
    }

    @Test
    @DisplayName("Should throw exception when email is not verified")
    void shouldThrowExceptionWhenEmailIsNotVerified() {
        // Arrange
        User unverifiedUser = User.builder()
                .id(1L)
                .uid(UUID.randomUUID())
                .email("test@example.com")
                .passwordHash("$2a$12$hashedpassword")
                .emailVerified(false)
                .isActive(true)
                .build();

        LoginRequest request = LoginRequest.builder()
                .tenantKey("test-tenant")
                .email("test@example.com")
                .password("SecurePass123")
                .build();

        when(tenantRepository.findActiveByTenantKey("test-tenant")).thenReturn(Optional.of(testTenant));
        when(userRepository.findActiveByEmail("test@example.com")).thenReturn(Optional.of(unverifiedUser));
        when(passwordService.verifyPassword("SecurePass123", unverifiedUser.getPasswordHash())).thenReturn(true);
        when(userTenantRepository.findByUserAndTenantAndIsActiveTrue(unverifiedUser, testTenant))
                .thenReturn(Optional.of(testUserTenant));

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(EmailNotVerifiedException.class);
    }

    // ========== REFRESH TESTS ==========

    @Test
    @DisplayName("Should refresh access token successfully")
    void shouldRefreshAccessTokenSuccessfully() {
        // Arrange
        when(refreshTokenRepository.findByToken("refresh_token_abc123"))
                .thenReturn(Optional.of(testRefreshToken));
        when(userTenantRepository.findByUserAndTenantAndIsActiveTrue(testUser, testTenant))
                .thenReturn(Optional.of(testUserTenant));
        when(jwtService.generateAccessToken(testUser, testUserTenant)).thenReturn("new_access_token");

        // Act
        AuthResponse response = authenticationService.refresh("refresh_token_abc123");

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("new_access_token");
        assertThat(response.getRefreshToken()).isEqualTo("refresh_token_abc123");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
    }

    @Test
    @DisplayName("Should throw exception when refresh token not found")
    void shouldThrowExceptionWhenRefreshTokenNotFound() {
        // Arrange
        when(refreshTokenRepository.findByToken("invalid_token")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.refresh("invalid_token"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("Invalid refresh token");
    }

    @Test
    @DisplayName("Should throw exception when refresh token is expired")
    void shouldThrowExceptionWhenRefreshTokenIsExpired() {
        // Arrange
        RefreshToken expiredToken = RefreshToken.builder()
                .token("expired_token")
                .user(testUser)
                .tenant(testTenant)
                .expiresAt(LocalDateTime.now().minusDays(1))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByToken("expired_token")).thenReturn(Optional.of(expiredToken));

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.refresh("expired_token"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired or revoked");
    }

    @Test
    @DisplayName("Should throw exception when refresh token is revoked")
    void shouldThrowExceptionWhenRefreshTokenIsRevoked() {
        // Arrange
        RefreshToken revokedToken = RefreshToken.builder()
                .token("revoked_token")
                .user(testUser)
                .tenant(testTenant)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .revoked(true)
                .build();

        when(refreshTokenRepository.findByToken("revoked_token")).thenReturn(Optional.of(revokedToken));

        // Act & Assert
        assertThatThrownBy(() -> authenticationService.refresh("revoked_token"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired or revoked");
    }

    // ========== LOGOUT TESTS ==========

    @Test
    @DisplayName("Should logout successfully and revoke token")
    void shouldLogoutSuccessfullyAndRevokeToken() {
        // Arrange
        when(refreshTokenRepository.findByToken("refresh_token_abc123"))
                .thenReturn(Optional.of(testRefreshToken));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(testRefreshToken);

        // Act
        authenticationService.logout("refresh_token_abc123");

        // Assert
        verify(refreshTokenRepository).save(argThat(token -> token.getRevoked()));
    }

    @Test
    @DisplayName("Should handle logout with non-existent token gracefully")
    void shouldHandleLogoutWithNonExistentTokenGracefully() {
        // Arrange
        when(refreshTokenRepository.findByToken("non_existent")).thenReturn(Optional.empty());

        // Act & Assert - should not throw exception
        assertThatCode(() -> authenticationService.logout("non_existent"))
                .doesNotThrowAnyException();

        verify(refreshTokenRepository, never()).save(any());
    }
}
