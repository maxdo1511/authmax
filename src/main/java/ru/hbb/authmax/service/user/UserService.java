package ru.hbb.authmax.service.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.FeatureFlagConfig;
import ru.hbb.authmax.dto.request.user.ChangeEmailRequest;
import ru.hbb.authmax.dto.request.user.ChangePasswordRequest;
import ru.hbb.authmax.dto.request.user.UpdateProfileRequest;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.exception.AuthenticationException;
import ru.hbb.authmax.exception.UserNotFoundException;
import ru.hbb.authmax.repository.RefreshTokenRepository;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;
import ru.hbb.authmax.security.TokenVersionService;
import ru.hbb.authmax.service.auth.PasswordService;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordService passwordService;
    private final FeatureFlagConfig featureFlags;
    private final EmailVerificationService emailVerificationService;
    private final TokenVersionService tokenVersionService;

    public User requireUser(String uid) {
        return userRepository.findActiveByUid(UUID.fromString(uid))
                .orElseThrow(() -> new UserNotFoundException("User not found"));
    }

    @Transactional
    public User updateProfile(String uid, UpdateProfileRequest request) {
        if (!featureFlags.isAllowChangeName()) {
            throw new AuthmaxException("Profile changes are disabled", "PROFILE_CHANGE_DISABLED",
                    HttpStatus.FORBIDDEN);
        }
        User user = requireUser(uid);
        if (request.getFirstName() != null) user.setFirstName(request.getFirstName());
        if (request.getLastName() != null) user.setLastName(request.getLastName());
        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(String uid, ChangePasswordRequest request) {
        if (!featureFlags.isAllowChangePassword()) {
            throw new AuthmaxException("Password changes are disabled", "PASSWORD_CHANGE_DISABLED",
                    HttpStatus.FORBIDDEN);
        }
        User user = requireUser(uid);
        if (user.getPasswordHash() == null
                || !passwordService.verifyPassword(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new AuthenticationException("Current password is incorrect");
        }
        if (!passwordService.isPasswordStrong(request.getNewPassword())) {
            throw new AuthmaxException(
                    "Password must be at least 8 characters and contain letters and numbers",
                    "WEAK_PASSWORD", HttpStatus.BAD_REQUEST);
        }
        user.setPasswordHash(passwordService.hashPassword(request.getNewPassword()));
        userRepository.save(user);
        // Force re-login on all devices.
        refreshTokenRepository.revokeAllByUserId(user.getId(), LocalDateTime.now());
    }

    @Transactional
    public void changeEmail(String uid, String tenantKey, ChangeEmailRequest request) {
        if (!featureFlags.isAllowChangeEmail()) {
            throw new AuthmaxException("Email changes are disabled", "EMAIL_CHANGE_DISABLED",
                    HttpStatus.FORBIDDEN);
        }
        User user = requireUser(uid);
        if (user.getPasswordHash() == null
                || !passwordService.verifyPassword(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new AuthenticationException("Current password is incorrect");
        }
        if (userRepository.existsActiveByEmail(request.getNewEmail())) {
            throw new AuthmaxException("Email is already in use", "EMAIL_ALREADY_EXISTS",
                    HttpStatus.CONFLICT);
        }
        user.setEmail(request.getNewEmail());
        user.setEmailVerified(false);
        userRepository.save(user);

        Tenant tenant = tenantRepository.findActiveByTenantKey(tenantKey).orElse(null);
        if (tenant != null) {
            emailVerificationService.issueAndEnqueue(user, tenant);
        }
    }

    /**
     * Bump the token version and revoke every refresh token — invalidates every active session
     * for this user across all devices and tenants.
     */
    @Transactional
    public void logoutAllDevices(String uid) {
        User user = requireUser(uid);
        userRepository.bumpTokenVersion(user.getUid());
        tokenVersionService.invalidate(user.getUid());
        refreshTokenRepository.revokeAllByUserId(user.getId(), LocalDateTime.now());
        log.info("User {} logged out from all devices", user.getUid());
    }
}
