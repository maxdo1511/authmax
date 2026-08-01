package ru.hbb.authmax.dto.response.validation;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ValidateTokenResponse {

    private boolean valid;
    private String userUid;
    private String email;
    private Boolean emailVerified;
    private String tenantKey;
    private List<String> roles;
    private String avatarUrl;
    private LocalDateTime expiresAt;
    private String reason;

    public static ValidateTokenResponse invalid(String reason) {
        return ValidateTokenResponse.builder().valid(false).reason(reason).build();
    }
}
