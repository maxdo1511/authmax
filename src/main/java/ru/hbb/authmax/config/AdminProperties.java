package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.admin")
@Data
public class AdminProperties {

    /**
     * Master key required to bootstrap (create) new tenants via {@code POST /api/v1/admin/tenant}.
     * Caller passes it as the {@code X-Admin-Key} header. Keep this secret.
     */
    private String registrationKey;

    /**
     * HTTP header used for the bootstrap key.
     */
    private String headerName = "X-Admin-Key";
}
