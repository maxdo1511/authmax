package ru.hbb.authmax.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Custom Exceptions Tests")
class CustomExceptionsTest {

    @Test
    @DisplayName("AuthenticationException should have correct properties")
    void authenticationExceptionShouldHaveCorrectProperties() {
        AuthenticationException exception = new AuthenticationException("Invalid credentials");

        assertThat(exception.getMessage()).isEqualTo("Invalid credentials");
        assertThat(exception.getCode()).isEqualTo("AUTHENTICATION_FAILED");
        assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("UserNotFoundException should support different constructors")
    void userNotFoundExceptionShouldSupportDifferentConstructors() {
        UserNotFoundException ex1 = new UserNotFoundException("Custom message");
        UserNotFoundException ex2 = new UserNotFoundException(123L);
        UserNotFoundException ex3 = new UserNotFoundException("test@example.com", "test-tenant");

        assertThat(ex1.getMessage()).isEqualTo("Custom message");
        assertThat(ex2.getMessage()).contains("123");
        assertThat(ex3.getMessage()).contains("test@example.com").contains("test-tenant");

        assertThat(ex1.getCode()).isEqualTo("USER_NOT_FOUND");
        assertThat(ex1.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("TenantNotFoundException should support different constructors")
    void tenantNotFoundExceptionShouldSupportDifferentConstructors() {
        TenantNotFoundException ex1 = new TenantNotFoundException("Custom message");
        TenantNotFoundException ex2 = TenantNotFoundException.byKey("test-tenant");
        TenantNotFoundException ex3 = new TenantNotFoundException(456L);

        assertThat(ex1.getMessage()).isEqualTo("Custom message");
        assertThat(ex2.getMessage()).contains("test-tenant");
        assertThat(ex3.getMessage()).contains("456");

        assertThat(ex1.getCode()).isEqualTo("TENANT_NOT_FOUND");
        assertThat(ex1.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("InvalidTokenException should have correct properties")
    void invalidTokenExceptionShouldHaveCorrectProperties() {
        InvalidTokenException exception = new InvalidTokenException("Token expired");

        assertThat(exception.getMessage()).isEqualTo("Token expired");
        assertThat(exception.getCode()).isEqualTo("INVALID_TOKEN");
        assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("EmailNotVerifiedException should support default message")
    void emailNotVerifiedExceptionShouldSupportDefaultMessage() {
        EmailNotVerifiedException ex1 = new EmailNotVerifiedException();
        EmailNotVerifiedException ex2 = new EmailNotVerifiedException("Custom message");

        assertThat(ex1.getMessage()).contains("verify your email");
        assertThat(ex2.getMessage()).isEqualTo("Custom message");

        assertThat(ex1.getCode()).isEqualTo("EMAIL_NOT_VERIFIED");
        assertThat(ex1.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("TwoFactorRequiredException should include challengeId")
    void twoFactorRequiredExceptionShouldIncludeChallengeId() {
        TwoFactorRequiredException exception = new TwoFactorRequiredException("challenge_123");

        assertThat(exception.getMessage()).contains("Two-factor authentication required");
        assertThat(exception.getChallengeId()).isEqualTo("challenge_123");
        assertThat(exception.getCode()).isEqualTo("2FA_REQUIRED");
        assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("RateLimitExceededException should include retryAfter")
    void rateLimitExceededExceptionShouldIncludeRetryAfter() {
        RateLimitExceededException ex1 = new RateLimitExceededException(300L);
        RateLimitExceededException ex2 = new RateLimitExceededException("Custom message", 600L);

        assertThat(ex1.getMessage()).contains("Too many requests");
        assertThat(ex1.getRetryAfterSeconds()).isEqualTo(300L);

        assertThat(ex2.getMessage()).isEqualTo("Custom message");
        assertThat(ex2.getRetryAfterSeconds()).isEqualTo(600L);

        assertThat(ex1.getCode()).isEqualTo("RATE_LIMIT_EXCEEDED");
        assertThat(ex1.getHttpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }
}
