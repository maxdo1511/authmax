package ru.hbb.authmax.dto.response.admin;

import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.TenantEmailDomain;

import java.time.LocalDateTime;

@Data
@Builder
public class EmailDomainResponse {
    private Long id;
    private String domain;
    private LocalDateTime createdAt;

    public static EmailDomainResponse from(TenantEmailDomain d) {
        return EmailDomainResponse.builder()
                .id(d.getId())
                .domain(d.getDomain())
                .createdAt(d.getCreatedAt())
                .build();
    }
}
