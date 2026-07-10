package ru.hbb.authmax.dto.response.user;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.User;

import java.time.LocalDateTime;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProfileResponse {
    private String uid;
    private String email;
    private Boolean emailVerified;
    private String firstName;
    private String lastName;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;
    private String avatarUrl;

    public static ProfileResponse from(User u) {
        return from(u, null);
    }

    public static ProfileResponse from(User u, String avatarUrl) {
        return ProfileResponse.builder()
                .uid(u.getUid().toString())
                .email(u.getEmail())
                .emailVerified(u.getEmailVerified())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .createdAt(u.getCreatedAt())
                .lastLoginAt(u.getLastLoginAt())
                .avatarUrl(avatarUrl)
                .build();
    }
}
