package ru.hbb.authmax.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tenant Entity Tests")
class TenantTest {

    private Tenant tenant;

    @BeforeEach
    void setUp() {
        tenant = Tenant.builder()
            .tenantKey("test-app")
            .name("Test Application")
            .description("Test application description")
            .build();
    }

    @Test
    @DisplayName("Should create tenant with default values")
    void shouldCreateTenantWithDefaultValues() {
        assertThat(tenant.getIsActive()).isTrue();
        assertThat(tenant.getAllowRegistration()).isTrue();
        assertThat(tenant.getAllowPasswordAuth()).isTrue();
        assertThat(tenant.getAllowOauth()).isFalse();
        assertThat(tenant.getAllowApiKeyAuth()).isFalse();
        assertThat(tenant.getEmailVerificationTtlHours()).isEqualTo(24);
        assertThat(tenant.getPasswordResetTtlHours()).isEqualTo(2);
        assertThat(tenant.getMaxLoginAttempts()).isEqualTo(5);
        assertThat(tenant.getLockoutDurationMinutes()).isEqualTo(30);
    }

    @Test
    @DisplayName("Should allow tenant-specific settings to override globals")
    void shouldAllowTenantSpecificSettingsToOverrideGlobals() {
        tenant.setRequireEmailVerification(false);
        tenant.setRequire2fa(true);
        tenant.setJwtAccessTtlSeconds(1800);
        tenant.setJwtRefreshTtlSeconds(5184000);

        assertThat(tenant.getRequireEmailVerification()).isFalse();
        assertThat(tenant.getRequire2fa()).isTrue();
        assertThat(tenant.getJwtAccessTtlSeconds()).isEqualTo(1800);
        assertThat(tenant.getJwtRefreshTtlSeconds()).isEqualTo(5184000);
    }

    @Test
    @DisplayName("Should support null tenant-specific settings for global fallback")
    void shouldSupportNullTenantSpecificSettingsForGlobalFallback() {
        Tenant newTenant = Tenant.builder()
            .tenantKey("new-app")
            .name("New App")
            .requireEmailVerification(null)
            .require2fa(null)
            .jwtAccessTtlSeconds(null)
            .build();

        assertThat(newTenant.getRequireEmailVerification()).isNull();
        assertThat(newTenant.getRequire2fa()).isNull();
        assertThat(newTenant.getJwtAccessTtlSeconds()).isNull();
    }

    @Test
    @DisplayName("Should configure rate limiting settings")
    void shouldConfigureRateLimitingSettings() {
        tenant.setMaxLoginAttempts(10);
        tenant.setLockoutDurationMinutes(60);

        assertThat(tenant.getMaxLoginAttempts()).isEqualTo(10);
        assertThat(tenant.getLockoutDurationMinutes()).isEqualTo(60);
    }

    @Test
    @DisplayName("Should support disabling tenant")
    void shouldSupportDisablingTenant() {
        tenant.setIsActive(false);
        assertThat(tenant.getIsActive()).isFalse();
    }
}
