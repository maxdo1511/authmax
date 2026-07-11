package ru.hbb.authmax.service.auth;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.hbb.authmax.config.JwtConfig;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.UserRole;
import ru.hbb.authmax.entity.UserTenant;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plain unit tests for the access-token lifetime logic in {@link JwtService}. JwtService only
 * depends on {@link JwtConfig}, so no Spring context or database is needed — the access-TTL
 * behaviour is exercised directly.
 */
@DisplayName("JwtService access-token TTL")
class JwtServiceAccessTtlTest {

    private static final int GLOBAL_ACCESS_TTL_SECONDS = 900;

    private JwtService jwtService;
    private User user;
    private Tenant tenant;
    private UserTenant userTenant;

    @BeforeEach
    void setUp() {
        JwtConfig jwtConfig = new JwtConfig();
        jwtConfig.setSecret("unit-test-secret-key-of-sufficient-length-for-hs512");
        jwtConfig.setAccessTtl(GLOBAL_ACCESS_TTL_SECONDS);
        jwtService = new JwtService(jwtConfig);

        user = User.builder()
                .id(1L)
                .uid(UUID.randomUUID())
                .email("ttl@example.com")
                .tokenVersion(0)
                .build();
        tenant = Tenant.builder()
                .id(1L)
                .tenantKey("mygame-web")
                .name("My Game")
                .build();
        userTenant = UserTenant.builder()
                .user(user)
                .tenant(tenant)
                .role(UserRole.USER)
                .build();
    }

    private long tokenTtlSeconds() {
        Claims claims = jwtService.validateToken(jwtService.generateAccessToken(user, userTenant));
        return (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000;
    }

    @Test
    @DisplayName("honors the tenant's jwtAccessTtlSeconds override")
    void usesTenantAccessTtlOverride() {
        tenant.setJwtAccessTtlSeconds(43200); // 12 hours

        assertThat(tokenTtlSeconds()).isEqualTo(43200);
    }

    @Test
    @DisplayName("falls back to the global config TTL when the tenant has no override")
    void fallsBackToGlobalAccessTtl() {
        tenant.setJwtAccessTtlSeconds(null);

        assertThat(tokenTtlSeconds()).isEqualTo(GLOBAL_ACCESS_TTL_SECONDS);
    }
}
