package ru.hbb.authmax.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.hbb.authmax.dto.response.common.ErrorResponse;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("GlobalExceptionHandler Tests")
class GlobalExceptionHandlerTest {

    @InjectMocks
    private GlobalExceptionHandler exceptionHandler;

    @Mock
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        when(request.getRequestURI()).thenReturn("/api/v1/test");
    }

    @Test
    @DisplayName("Should handle AuthmaxException")
    void shouldHandleAuthmaxException() {
        AuthmaxException exception = new AuthenticationException("Invalid credentials");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAuthmaxException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getSuccess()).isFalse();
        assertThat(response.getBody().getError().getCode()).isEqualTo("AUTHENTICATION_FAILED");
        assertThat(response.getBody().getError().getMessage()).isEqualTo("Invalid credentials");
        assertThat(response.getBody().getPath()).isEqualTo("/api/v1/test");
    }

    @Test
    @DisplayName("Should handle UserNotFoundException")
    void shouldHandleUserNotFoundException() {
        UserNotFoundException exception = new UserNotFoundException("test@example.com", "test-tenant");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAuthmaxException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("USER_NOT_FOUND");
    }

    @Test
    @DisplayName("Should handle TwoFactorRequiredException with challengeId")
    void shouldHandleTwoFactorRequiredExceptionWithChallengeId() {
        TwoFactorRequiredException exception = new TwoFactorRequiredException("challenge_123");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAuthmaxException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("2FA_REQUIRED");
        assertThat(response.getBody().getError().getDetails()).isNotNull();
        assertThat(response.getBody().getError().getDetails().get("challengeId")).isEqualTo("challenge_123");
    }

    @Test
    @DisplayName("Should handle RateLimitExceededException with retryAfter")
    void shouldHandleRateLimitExceededExceptionWithRetryAfter() {
        RateLimitExceededException exception = new RateLimitExceededException(300L);

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAuthmaxException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("RATE_LIMIT_EXCEEDED");
        assertThat(response.getBody().getError().getDetails()).isNotNull();
        assertThat(response.getBody().getError().getDetails().get("retryAfter")).isEqualTo(300L);
    }

    @Test
    @DisplayName("Should handle MethodArgumentNotValidException")
    void shouldHandleMethodArgumentNotValidException() {
        MethodArgumentNotValidException exception = mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);

        FieldError fieldError1 = new FieldError("user", "email", "must not be empty");
        FieldError fieldError2 = new FieldError("user", "password", "must be at least 8 characters");

        when(exception.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(fieldError1, fieldError2));

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("VALIDATION_ERROR");
        assertThat(response.getBody().getError().getDetails()).isNotNull();
        assertThat(response.getBody().getError().getDetails()).containsKeys("email", "password");
    }

    @Test
    @DisplayName("Should handle BadCredentialsException")
    void shouldHandleBadCredentialsException() {
        BadCredentialsException exception = new BadCredentialsException("Bad credentials");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleBadCredentials(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(response.getBody().getError().getMessage()).isEqualTo("Invalid email or password");
    }

    @Test
    @DisplayName("Should handle AccessDeniedException")
    void shouldHandleAccessDeniedException() {
        AccessDeniedException exception = new AccessDeniedException("Access denied");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAccessDenied(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("ACCESS_DENIED");
    }

    @Test
    @DisplayName("Should handle HttpMessageNotReadableException")
    void shouldHandleHttpMessageNotReadableException() {
        HttpMessageNotReadableException exception = mock(HttpMessageNotReadableException.class);
        when(exception.getMessage()).thenReturn("Malformed JSON");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleHttpMessageNotReadable(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("Should handle MethodArgumentTypeMismatchException")
    void shouldHandleMethodArgumentTypeMismatchException() {
        MethodArgumentTypeMismatchException exception = mock(MethodArgumentTypeMismatchException.class);

        when(exception.getName()).thenReturn("id");
        when(exception.getValue()).thenReturn("invalid");
        when(exception.getRequiredType()).thenReturn((Class) Long.class);

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleTypeMismatch(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("TYPE_MISMATCH");
        assertThat(response.getBody().getError().getMessage()).contains("id");
        assertThat(response.getBody().getError().getMessage()).contains("Long");
    }

    @Test
    @DisplayName("Should handle generic Exception")
    void shouldHandleGenericException() {
        Exception exception = new RuntimeException("Unexpected error");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleGenericException(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError().getCode()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(response.getBody().getError().getMessage()).isEqualTo("An unexpected error occurred. Please try again later.");
    }

    @Test
    @DisplayName("Should include timestamp in error response")
    void shouldIncludeTimestampInErrorResponse() {
        AuthenticationException exception = new AuthenticationException("Test error");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAuthmaxException(exception, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("Should set success to false for all error responses")
    void shouldSetSuccessToFalseForAllErrorResponses() {
        AuthenticationException exception = new AuthenticationException("Test error");

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAuthmaxException(exception, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getSuccess()).isFalse();
    }
}
