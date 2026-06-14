package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.audit")
@Data
public class AuditProperties {

    /**
     * If false, audit calls become no-ops. Useful for tests or when an external SIEM owns
     * security event capture.
     */
    private boolean enabled = true;
}
