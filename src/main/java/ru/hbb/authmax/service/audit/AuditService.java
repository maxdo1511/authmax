package ru.hbb.authmax.service.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.AuditProperties;
import ru.hbb.authmax.entity.AuditLog;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.repository.AuditLogRepository;

import java.util.Map;

/**
 * Persists security-relevant events. Calls become a no-op when {@code app.audit.enabled=false}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository repository;
    private final AuditProperties properties;
    private final ObjectMapper objectMapper;

    @Transactional
    public void record(String action, User user, Tenant tenant, boolean success,
                       String ipAddress, String userAgent, Map<String, Object> details) {
        if (!properties.isEnabled()) {
            return;
        }
        String detailsJson;
        try {
            detailsJson = details == null ? null : objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize audit details for action={}", action);
            detailsJson = null;
        }
        AuditLog log = AuditLog.builder()
                .action(action)
                .user(user)
                .tenant(tenant)
                .success(success)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .details(detailsJson)
                .build();
        repository.save(log);
    }
}
