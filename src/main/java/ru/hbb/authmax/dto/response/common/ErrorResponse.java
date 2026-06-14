package ru.hbb.authmax.dto.response.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Standard error response format for all API errors
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    /**
     * Always false for error responses
     */
    @Builder.Default
    private Boolean success = false;

    /**
     * Error details
     */
    private ErrorDetails error;

    /**
     * Timestamp of the error
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    /**
     * Request path where error occurred
     */
    private String path;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ErrorDetails {
        /**
         * Error code (e.g., "USER_NOT_FOUND", "INVALID_TOKEN")
         */
        private String code;

        /**
         * Human-readable error message
         */
        private String message;

        /**
         * Additional error details (optional)
         */
        private Map<String, Object> details;
    }

    /**
     * Create error response with code and message
     */
    public static ErrorResponse of(String code, String message, String path) {
        return ErrorResponse.builder()
            .error(ErrorDetails.builder()
                .code(code)
                .message(message)
                .build())
            .path(path)
            .build();
    }

    /**
     * Create error response with code, message, and details
     */
    public static ErrorResponse of(String code, String message, Map<String, Object> details, String path) {
        return ErrorResponse.builder()
            .error(ErrorDetails.builder()
                .code(code)
                .message(message)
                .details(details)
                .build())
            .path(path)
            .build();
    }
}
