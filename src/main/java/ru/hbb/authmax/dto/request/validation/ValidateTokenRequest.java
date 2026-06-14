package ru.hbb.authmax.dto.request.validation;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ValidateTokenRequest {

    @NotBlank
    private String token;

    /**
     * Optional. When provided the server will assert that the token belongs to this tenant.
     * Otherwise the validator falls back to the tenant key of the calling API key.
     */
    private String tenantKey;
}
