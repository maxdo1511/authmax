package ru.hbb.authmax.service.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.JwtConfig;
import ru.hbb.authmax.dto.request.auth.LoginRequest;
import ru.hbb.authmax.dto.request.auth.RegisterRequest;
import ru.hbb.authmax.dto.response.auth.AuthResponse;
import ru.hbb.authmax.dto.response.auth.RegisterResponse;
import ru.hbb.authmax.entity.*;
import ru.hbb.authmax.exception.*;
import ru.hbb.authmax.repository.*;
import ru.hbb.authmax.service.audit.AuditAction;
import ru.hbb.authmax.service.audit.AuditService;
import ru.hbb.authmax.service.tenant.InvitationService;
import ru.hbb.authmax.service.tenant.RegistrationPolicyService;
import ru.hbb.authmax.service.user.EmailVerificationService;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

/**
 * Service for user authentication operations (login, register, logout)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthenticationService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final UserTenantRepository userTenantRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final JwtConfig jwtConfig;
    private final PasswordService passwordService;
    private final EmailVerificationService emailVerificationService;
    private final LoginRateLimiter loginRateLimiter;
    private final AuditService auditService;
    private final TwoFactorService twoFactorService;
    private final RegistrationPolicyService registrationPolicyService;
    private final InvitationService invitationService;

    /**
     * Register new user
     */
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        log.info("Attempting to register user: {}, tenant: {}", request.getEmail(), request.getTenantKey());

        // Check if tenant exists and is active
        Tenant tenant = tenantRepository.findActiveByTenantKey(request.getTenantKey())
                .orElseThrow(() -> TenantNotFoundException.byKey(request.getTenantKey()));

        // Enforce the tenant's registration policy (disabled / domain-whitelist / invite-only).
        // OPEN tenants pass through. A successfully validated invite is returned so we can apply
        // its role and skip email verification below.
        TenantInvitation invitation = enforceRegistrationPolicy(tenant, request.getEmail(),
                request.getInviteToken());

        // Check if user already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AuthmaxException("User with this email already exists",
                    "EMAIL_ALREADY_EXISTS", HttpStatus.CONFLICT);
        }

        // Validate password strength
        if (!passwordService.isPasswordStrong(request.getPassword())) {
            throw new AuthmaxException(
                    "Password must be at least 8 characters and contain letters and numbers",
                    "WEAK_PASSWORD", HttpStatus.BAD_REQUEST);
        }

        // An invited user's email was vouched for by the admin → consider it pre-verified.
        boolean invited = invitation != null;

        // Create user
        User user = User.builder()
                .email(request.getEmail())
                .passwordHash(passwordService.hashPassword(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .emailVerified(invited)
                .isActive(true)
                .isDeleted(false)
                .build();

        user = userRepository.save(user);
        log.info("User created successfully: {}", user.getUid());

        // Create user-tenant relationship (invited users get the role from the invitation)
        UserTenant userTenant = UserTenant.builder()
                .user(user)
                .tenant(tenant)
                .role(invited ? invitation.getRole() : UserRole.USER)
                .twoFaEnabled(false)
                .isActive(true)
                .build();

        userTenantRepository.save(userTenant);
        log.info("User-tenant relationship created for user: {}, tenant: {}", user.getUid(), tenant.getTenantKey());

        if (invited) {
            invitationService.accept(invitation);
        }

        // Check if email verification is required (skipped for invited, pre-verified users)
        boolean requireEmailVerification = !invited
                && (tenant.getRequireEmailVerification() != null
                        ? tenant.getRequireEmailVerification()
                        : true); // Default: require

        if (requireEmailVerification) {
            emailVerificationService.issueAndEnqueue(user, tenant);
        }

        auditService.record(AuditAction.REGISTER, user, tenant, true, null, null,
                Map.of("email", user.getEmail()));

        return RegisterResponse.builder()
                .userId(user.getUid().toString())
                .email(user.getEmail())
                .emailVerificationRequired(requireEmailVerification)
                .message(requireEmailVerification
                        ? "Registration successful. Please verify your email."
                        : "Registration successful.")
                .build();
    }

    /**
     * Apply the tenant's registration policy to an account-creation attempt.
     *
     * @return the validated invitation when the tenant is INVITE_ONLY, otherwise {@code null}.
     * @throws AuthmaxException if registration is not permitted for this email.
     */
    private TenantInvitation enforceRegistrationPolicy(Tenant tenant, String email, String inviteToken) {
        switch (registrationPolicyService.effectiveMode(tenant)) {
            case DISABLED:
                throw new AuthmaxException("Registration is disabled for this tenant",
                        "REGISTRATION_DISABLED", HttpStatus.FORBIDDEN);
            case DOMAIN_WHITELIST:
                if (!registrationPolicyService.matchesWhitelist(tenant, email)) {
                    throw new AuthmaxException("Email domain is not allowed for this tenant",
                            "EMAIL_DOMAIN_NOT_ALLOWED", HttpStatus.FORBIDDEN);
                }
                return null;
            case INVITE_ONLY:
                return invitationService.requireValid(tenant, email, inviteToken);
            case OPEN:
            default:
                return null;
        }
    }

    /**
     * Create membership for a user who isn't yet in the tenant, if auto-join by domain allows it;
     * otherwise deny access exactly as before.
     */
    private UserTenant autoJoinOrDeny(User user, Tenant tenant) {
        if (registrationPolicyService.canAutoJoin(tenant, user.getEmail())) {
            log.info("Auto-joining user={} to tenant={} by email domain", user.getUid(), tenant.getTenantKey());
            return userTenantRepository.save(UserTenant.builder()
                    .user(user)
                    .tenant(tenant)
                    .role(UserRole.USER)
                    .twoFaEnabled(false)
                    .isActive(true)
                    .build());
        }
        throw new AuthenticationException("User does not have access to this tenant");
    }

    /**
     * Authenticate user and return JWT tokens
     */
    @Transactional
    public AuthResponse login(LoginRequest request) {
        log.info("Attempting login for user: {}, tenant: {}", request.getEmail(), request.getTenantKey());

        // Check if tenant exists and is active
        Tenant tenant = tenantRepository.findActiveByTenantKey(request.getTenantKey())
                .orElseThrow(() -> TenantNotFoundException.byKey(request.getTenantKey()));

        // Pre-flight rate limit check (before we even look up the user) so we don't leak existence.
        loginRateLimiter.enforce(request.getEmail(), tenant);

        // Find active user by email
        User user = userRepository.findActiveByEmail(request.getEmail()).orElse(null);
        if (user == null) {
            loginRateLimiter.recordFailure(request.getEmail(), tenant, request.getIpAddress(), "user_not_found");
            throw new AuthenticationException("Invalid email or password");
        }

        // Verify password
        if (user.getPasswordHash() == null
                || !passwordService.verifyPassword(request.getPassword(), user.getPasswordHash())) {
            loginRateLimiter.recordFailure(request.getEmail(), tenant, request.getIpAddress(), "bad_password");
            log.warn("Failed login attempt for user: {}", request.getEmail());
            throw new AuthenticationException("Invalid email or password");
        }

        // Check if user has access to this tenant. With auto-join enabled, a user whose email
        // domain matches the allow-list is attached to the tenant on the fly instead of being
        // rejected.
        UserTenant userTenant = userTenantRepository.findByUserAndTenantAndIsActiveTrue(user, tenant)
                .orElseGet(() -> autoJoinOrDeny(user, tenant));

        // Check if email verification is required
        boolean requireEmailVerification = tenant.getRequireEmailVerification() != null
                ? tenant.getRequireEmailVerification()
                : true; // Default: require

        if (requireEmailVerification && !user.getEmailVerified()) {
            throw new EmailNotVerifiedException();
        }

        if (isTwoFactorRequired(tenant, userTenant)) {
            String challengeId = twoFactorService.issueChallenge(user, tenant);
            auditService.record(AuditAction.TWO_FA_CHALLENGE_ISSUED, user, tenant, true,
                    request.getIpAddress(), request.getUserAgent(), null);
            throw new TwoFactorRequiredException(challengeId);
        }

        return finalizeLogin(user, userTenant, tenant,
                request.getDeviceId(), request.getUserAgent(), request.getIpAddress());
    }

    /**
     * Second step of 2FA login. Verifies the code and returns tokens.
     */
    @Transactional
    public AuthResponse completeTwoFactor(String challengeId, String code,
                                          String deviceId, String userAgent, String ipAddress) {
        TwoFactorToken token = twoFactorService.verify(challengeId, code);
        User user = token.getUser();
        Tenant tenant = token.getTenant();
        UserTenant userTenant = userTenantRepository.findByUserAndTenantAndIsActiveTrue(user, tenant)
                .orElseThrow(() -> new AuthenticationException("User access to tenant is inactive"));
        auditService.record(AuditAction.TWO_FA_VERIFIED, user, tenant, true,
                ipAddress, userAgent, null);
        return finalizeLogin(user, userTenant, tenant, deviceId, userAgent, ipAddress);
    }

    private boolean isTwoFactorRequired(Tenant tenant, UserTenant userTenant) {
        if (Boolean.TRUE.equals(userTenant.getTwoFaEnabled())) return true;
        return Boolean.TRUE.equals(tenant.getRequire2fa());
    }

    /**
     * Public so external flows (OAuth, future SAML) can issue the same tokens once they've
     * resolved a user/tenant pair through their own protocol.
     */
    @Transactional
    public AuthResponse finalizeLogin(User user, UserTenant userTenant, Tenant tenant,
                                       String deviceId, String userAgent, String ipAddress) {
        userTenant.recordLogin();
        userTenantRepository.save(userTenant);
        loginRateLimiter.recordSuccess(user.getEmail(), tenant, ipAddress);
        auditService.record(AuditAction.LOGIN, user, tenant, true, ipAddress, userAgent, null);

        String accessToken = jwtService.generateAccessToken(user, userTenant);
        String refreshToken = jwtService.generateRefreshToken();

        int accessTtlSeconds = tenant.getJwtAccessTtlSeconds() != null
                ? tenant.getJwtAccessTtlSeconds() : jwtConfig.getAccessTtl();
        int refreshTtlSeconds = tenant.getJwtRefreshTtlSeconds() != null
                ? tenant.getJwtRefreshTtlSeconds() : jwtConfig.getRefreshTtl();

        RefreshToken refreshTokenEntity = RefreshToken.builder()
                .token(refreshToken)
                .user(user)
                .tenant(tenant)
                .expiresAt(LocalDateTime.now().plusSeconds(refreshTtlSeconds))
                .deviceId(deviceId)
                .userAgent(userAgent)
                .ipAddress(ipAddress)
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshTokenEntity);

        log.info("Login finalized user={} tenant={}", user.getUid(), tenant.getTenantKey());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(accessTtlSeconds)
                .tokenType("Bearer")
                .user(AuthResponse.UserInfo.builder()
                        .uid(user.getUid().toString())
                        .email(user.getEmail())
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .emailVerified(user.getEmailVerified())
                        .tenantKey(tenant.getTenantKey())
                        .role(userTenant.getRole().name())
                        .build())
                .build();
    }

    /**
     * Refresh access token using refresh token
     */
    @Transactional
    public AuthResponse refresh(String refreshTokenValue) {
        log.info("Attempting to refresh access token");

        // Find refresh token in database
        RefreshToken refreshToken = refreshTokenRepository.findByToken(refreshTokenValue)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        // Validate refresh token
        if (!refreshToken.isValid()) {
            throw new InvalidTokenException("Refresh token is expired or revoked");
        }

        User user = refreshToken.getUser();
        Tenant tenant = refreshToken.getTenant();

        // Get user-tenant relationship
        UserTenant userTenant = userTenantRepository.findByUserAndTenantAndIsActiveTrue(user, tenant)
                .orElseThrow(() -> new AuthenticationException("User access to tenant is inactive"));

        // Generate new access token
        String accessToken = jwtService.generateAccessToken(user, userTenant);

        // Calculate access token TTL (mirrors JwtService: tenant override, else global config)
        int accessTtlSeconds = tenant.getJwtAccessTtlSeconds() != null
                ? tenant.getJwtAccessTtlSeconds()
                : jwtConfig.getAccessTtl();

        log.info("Access token refreshed for user: {}", user.getUid());

        // Return new access token (refresh token stays the same)
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenValue)
                .expiresIn(accessTtlSeconds)
                .tokenType("Bearer")
                .user(AuthResponse.UserInfo.builder()
                        .uid(user.getUid().toString())
                        .email(user.getEmail())
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .emailVerified(user.getEmailVerified())
                        .tenantKey(tenant.getTenantKey())
                        .role(userTenant.getRole().name())
                        .build())
                .build();
    }

    /**
     * Logout user by revoking refresh token
     */
    @Transactional
    public void logout(String refreshTokenValue) {
        log.info("Attempting logout");

        // Find and revoke refresh token
        Optional<RefreshToken> refreshToken = refreshTokenRepository.findByToken(refreshTokenValue);

        if (refreshToken.isPresent()) {
            RefreshToken token = refreshToken.get();
            token.revoke();
            refreshTokenRepository.save(token);
            auditService.record(AuditAction.LOGOUT, token.getUser(), token.getTenant(), true,
                    null, null, null);
            log.info("Refresh token revoked for user: {}", token.getUser().getUid());
        } else {
            log.warn("Logout attempted with non-existent refresh token");
        }
    }
}
