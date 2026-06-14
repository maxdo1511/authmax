package ru.hbb.authmax.dto.response.admin;

import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.UserTenant;

import java.time.LocalDateTime;

@Data
@Builder
public class TenantUserResponse {
    private String uid;
    private String email;
    private String firstName;
    private String lastName;
    private Boolean emailVerified;
    private String role;
    private Boolean twoFaEnabled;
    private LocalDateTime firstLoginAt;
    private LocalDateTime lastLoginAt;
    private Boolean isActive;

    public static TenantUserResponse from(UserTenant ut) {
        var u = ut.getUser();
        return TenantUserResponse.builder()
                .uid(u.getUid().toString())
                .email(u.getEmail())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .emailVerified(u.getEmailVerified())
                .role(ut.getRole().name())
                .twoFaEnabled(ut.getTwoFaEnabled())
                .firstLoginAt(ut.getFirstLoginAt())
                .lastLoginAt(ut.getLastLoginAt())
                .isActive(ut.getIsActive())
                .build();
    }
}
