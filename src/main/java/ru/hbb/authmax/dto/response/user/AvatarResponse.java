package ru.hbb.authmax.dto.response.user;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.service.avatar.AvatarService;

import java.time.LocalDateTime;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AvatarResponse {
    private String url;
    private LocalDateTime updatedAt;

    public static AvatarResponse from(AvatarService.AvatarView view) {
        return AvatarResponse.builder()
                .url(view.url())
                .updatedAt(view.updatedAt())
                .build();
    }
}
