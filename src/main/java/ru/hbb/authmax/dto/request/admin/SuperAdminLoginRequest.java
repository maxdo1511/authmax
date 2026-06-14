package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SuperAdminLoginRequest {
    @NotBlank
    private String username;

    @NotBlank
    private String password;
}
