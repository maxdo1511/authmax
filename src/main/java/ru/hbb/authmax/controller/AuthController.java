package ru.hbb.authmax.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.hbb.authmax.dto.response.common.ApiResponse;
import ru.hbb.authmax.dto.request.auth.LoginRequest;
import ru.hbb.authmax.dto.request.auth.LogoutRequest;
import ru.hbb.authmax.dto.request.auth.RefreshTokenRequest;
import ru.hbb.authmax.dto.request.auth.RegisterRequest;
import ru.hbb.authmax.dto.request.auth.ForgotPasswordRequest;
import ru.hbb.authmax.dto.request.auth.ResendVerificationRequest;
import ru.hbb.authmax.dto.request.auth.ResetPasswordRequest;
import ru.hbb.authmax.dto.request.auth.TwoFactorRequest;
import ru.hbb.authmax.dto.request.auth.VerifyEmailRequest;
import ru.hbb.authmax.dto.response.auth.AuthResponse;
import ru.hbb.authmax.dto.response.auth.RegisterResponse;
import ru.hbb.authmax.service.auth.AuthenticationService;
import ru.hbb.authmax.service.user.EmailVerificationService;
import ru.hbb.authmax.service.user.PasswordResetService;

/**
 * REST Controller for authentication operations
 * Base path: /api/v1/auth
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthenticationService authenticationService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;

    /**
     * Register new user
     * POST /api/v1/auth/register
     */
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegisterResponse>> register(@Valid @RequestBody RegisterRequest request) {
        log.info("Register request received for email: {}, tenant: {}", request.getEmail(), request.getTenantKey());

        RegisterResponse response = authenticationService.register(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    /**
     * Login user
     * POST /api/v1/auth/login
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        log.info("Login request received for email: {}, tenant: {}", request.getEmail(), request.getTenantKey());

        AuthResponse response = authenticationService.login(request);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Refresh access token
     * POST /api/v1/auth/refresh
     */
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        log.info("Refresh token request received");

        AuthResponse response = authenticationService.refresh(request.getRefreshToken());

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Logout user (revoke refresh token)
     * POST /api/v1/auth/logout
     */
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody LogoutRequest request) {
        log.info("Logout request received");

        authenticationService.logout(request.getRefreshToken());

        return ResponseEntity.ok(ApiResponse.success("Logged out successfully"));
    }

    @PostMapping("/login/2fa")
    public ResponseEntity<ApiResponse<AuthResponse>> completeTwoFactor(@Valid @RequestBody TwoFactorRequest request) {
        AuthResponse response = authenticationService.completeTwoFactor(
                request.getChallengeId(), request.getCode(),
                request.getDeviceId(), request.getUserAgent(), request.getIpAddress());
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verify(request.getToken());
        return ResponseEntity.ok(ApiResponse.success("Email verified"));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<ApiResponse<Void>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request) {
        emailVerificationService.resend(request.getEmail(), request.getTenantKey());
        return ResponseEntity.ok(ApiResponse.success("Verification email queued"));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.getEmail(), request.getTenantKey());
        // Always return success to avoid leaking whether the email exists.
        return ResponseEntity.ok(ApiResponse.success("If the account exists, reset link sent"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.reset(request.getToken(), request.getNewPassword());
        return ResponseEntity.ok(ApiResponse.success("Password reset"));
    }
}
