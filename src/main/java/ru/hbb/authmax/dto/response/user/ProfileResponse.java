package ru.hbb.authmax.dto.response.user;

import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.User;

import java.time.LocalDateTime;

@Data
@Builder
public class ProfileResponse {
    private String uid;
    private String email;
    private Boolean emailVerified;
    private String firstName;
    private String lastName;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;

    public static ProfileResponse from(User u) {
        return ProfileResponse.builder()
                .uid(u.getUid().toString())
                .email(u.getEmail())
                .emailVerified(u.getEmailVerified())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .createdAt(u.getCreatedAt())
                .lastLoginAt(u.getLastLoginAt())
                .build();
    }
}
