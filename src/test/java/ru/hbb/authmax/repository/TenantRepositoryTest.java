package ru.hbb.authmax.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TenantRepository Integration Tests")
class TenantRepositoryTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Should find default tenant seeded by migration")
    void shouldFindDefaultTenantSeededByMigration() {
        Optional<Tenant> defaultTenant = tenantRepository.findByTenantKey("default");

        assertThat(defaultTenant).isPresent();
        assertThat(defaultTenant.get().getName()).isEqualTo("Default Application");
        assertThat(defaultTenant.get().getIsActive()).isTrue();
    }

    @Test
    @DisplayName("Should save and find tenant by tenant key")
    void shouldSaveAndFindTenantByTenantKey() {
        Tenant tenant = Tenant.builder()
            .tenantKey("test-app")
            .name("Test Application")
            .description("Test app description")
            .build();

        tenant = tenantRepository.save(tenant);

        Optional<Tenant> found = tenantRepository.findByTenantKey("test-app");

        assertThat(found).isPresent();
        assertThat(found.get().getTenantKey()).isEqualTo("test-app");
        assertThat(found.get().getName()).isEqualTo("Test Application");
    }

    @Test
    @DisplayName("Should find active tenant by tenant key")
    void shouldFindActiveTenantByTenantKey() {
        Tenant activeTenant = Tenant.builder()
            .tenantKey("active-app")
            .name("Active App")
            .isActive(true)
            .build();
        tenantRepository.save(activeTenant);

        Tenant inactiveTenant = Tenant.builder()
            .tenantKey("inactive-app")
            .name("Inactive App")
            .isActive(false)
            .build();
        tenantRepository.save(inactiveTenant);

        Optional<Tenant> foundActive = tenantRepository.findActiveByTenantKey("active-app");
        Optional<Tenant> foundInactive = tenantRepository.findActiveByTenantKey("inactive-app");

        assertThat(foundActive).isPresent();
        assertThat(foundInactive).isEmpty();
    }

    @Test
    @DisplayName("Should check if tenant key exists")
    void shouldCheckIfTenantKeyExists() {
        Tenant tenant = Tenant.builder()
            .tenantKey("exists-app")
            .name("Exists App")
            .build();
        tenantRepository.save(tenant);

        boolean exists = tenantRepository.existsByTenantKey("exists-app");
        boolean notExists = tenantRepository.existsByTenantKey("notexists-app");

        assertThat(exists).isTrue();
        assertThat(notExists).isFalse();
    }

    @Test
    @DisplayName("Should check if active tenant exists")
    void shouldCheckIfActiveTenantExists() {
        Tenant activeTenant = Tenant.builder()
            .tenantKey("active-check")
            .name("Active Check")
            .isActive(true)
            .build();
        tenantRepository.save(activeTenant);

        Tenant inactiveTenant = Tenant.builder()
            .tenantKey("inactive-check")
            .name("Inactive Check")
            .isActive(false)
            .build();
        tenantRepository.save(inactiveTenant);

        boolean activeExists = tenantRepository.existsActiveByTenantKey("active-check");
        boolean inactiveExists = tenantRepository.existsActiveByTenantKey("inactive-check");

        assertThat(activeExists).isTrue();
        assertThat(inactiveExists).isFalse();
    }

    @Test
    @DisplayName("Should store tenant-specific settings")
    void shouldStoreTenantSpecificSettings() {
        Tenant tenant = Tenant.builder()
            .tenantKey("custom-app")
            .name("Custom App")
            .requireEmailVerification(false)
            .require2fa(true)
            .jwtAccessTtlSeconds(1800)
            .jwtRefreshTtlSeconds(5184000)
            .maxLoginAttempts(10)
            .lockoutDurationMinutes(60)
            .build();

        tenant = tenantRepository.save(tenant);

        Optional<Tenant> found = tenantRepository.findByTenantKey("custom-app");

        assertThat(found).isPresent();
        assertThat(found.get().getRequireEmailVerification()).isFalse();
        assertThat(found.get().getRequire2fa()).isTrue();
        assertThat(found.get().getJwtAccessTtlSeconds()).isEqualTo(1800);
        assertThat(found.get().getJwtRefreshTtlSeconds()).isEqualTo(5184000);
        assertThat(found.get().getMaxLoginAttempts()).isEqualTo(10);
        assertThat(found.get().getLockoutDurationMinutes()).isEqualTo(60);
    }
}
