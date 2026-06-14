package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class CreateApiKeyRequest {

    @NotBlank
    @Size(max = 255)
    private String name;

    @Size(max = 2000)
    private String description;

    /**
     * Null/empty = use defaults from app.api-key.default-scopes.
     */
    private List<String> scopes;

    /**
     * Null = never expires.
     */
    private LocalDateTime expiresAt;
}
