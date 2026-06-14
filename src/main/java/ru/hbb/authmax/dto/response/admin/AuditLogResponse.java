package ru.hbb.authmax.dto.response.admin;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.AuditLog;

import java.time.LocalDateTime;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuditLogResponse {
    private Long id;
    private String action;
    private String userEmail;
    private String userUid;
    private String tenantKey;
    private Boolean success;
    private String ipAddress;
    private String userAgent;
    private String details;
    private LocalDateTime createdAt;

    public static AuditLogResponse from(AuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .action(log.getAction())
                .userEmail(log.getUser() != null ? log.getUser().getEmail() : null)
                .userUid(log.getUser() != null ? log.getUser().getUid().toString() : null)
                .tenantKey(log.getTenant() != null ? log.getTenant().getTenantKey() : null)
                .success(log.getSuccess())
                .ipAddress(log.getIpAddress())
                .userAgent(log.getUserAgent())
                .details(log.getDetails())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
