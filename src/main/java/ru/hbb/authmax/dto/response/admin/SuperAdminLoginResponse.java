package ru.hbb.authmax.dto.response.admin;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SuperAdminLoginResponse {
    private String accessToken;
    private String tokenType;
    private long expiresIn;
}
