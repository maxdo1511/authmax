package ru.hbb.authmax.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TwoFactorRequest {
    @NotBlank
    private String challengeId;

    @NotBlank
    private String code;

    private String deviceId;
    private String userAgent;
    private String ipAddress;
}
