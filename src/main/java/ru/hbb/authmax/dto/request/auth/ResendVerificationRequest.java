package ru.hbb.authmax.dto.request.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ResendVerificationRequest {
    @NotBlank @Email
    private String email;

    @NotBlank
    private String tenantKey;
}
