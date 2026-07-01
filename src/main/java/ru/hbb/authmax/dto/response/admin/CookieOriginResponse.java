package ru.hbb.authmax.dto.response.admin;

import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.TenantCookieOrigin;

import java.time.LocalDateTime;

@Data
@Builder
public class CookieOriginResponse {
    private Long id;
    private String origin;
    private LocalDateTime createdAt;

    public static CookieOriginResponse from(TenantCookieOrigin o) {
        return CookieOriginResponse.builder()
                .id(o.getId())
                .origin(o.getOrigin())
                .createdAt(o.getCreatedAt())
                .build();
    }
}
