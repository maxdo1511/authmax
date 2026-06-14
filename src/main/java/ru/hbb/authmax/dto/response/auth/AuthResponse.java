package ru.hbb.authmax.dto.response.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for successful authentication (login/register)
 * Contains JWT tokens and user information
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private String accessToken;
    private String refreshToken;
    private int expiresIn; // Access token TTL in seconds
    private String tokenType; // "Bearer"
    private UserInfo user;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfo {
        private String uid;
        private String email;
        private String firstName;
        private String lastName;
        private boolean emailVerified;
        private String tenantKey;
        private String role;
    }
}
