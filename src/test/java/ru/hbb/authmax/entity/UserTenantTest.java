package ru.hbb.authmax.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UserTenant Entity Tests")
class UserTenantTest {

    private User user;
    private Tenant tenant;
    private UserTenant userTenant;

    @BeforeEach
    void setUp() {
        user = User.builder()
            .email("test@example.com")
            .build();

        tenant = Tenant.builder()
            .tenantKey("test-app")
            .name("Test App")
            .build();

        userTenant = UserTenant.builder()
            .user(user)
            .tenant(tenant)
            .build();
    }

    @Test
    @DisplayName("Should create user-tenant relationship with default values")
    void shouldCreateUserTenantWithDefaultValues() {
        assertThat(userTenant.getRole()).isEqualTo(UserRole.USER);
        assertThat(userTenant.getIsActive()).isTrue();
        assertThat(userTenant.getTwoFaEnabled()).isFalse();
    }

    @Test
    @DisplayName("Should support different roles")
    void shouldSupportDifferentRoles() {
        UserTenant adminUserTenant = UserTenant.builder()
            .user(user)
            .tenant(tenant)
            .role(UserRole.ADMIN)
            .build();

        UserTenant tenantAdminUserTenant = UserTenant.builder()
            .user(user)
            .tenant(tenant)
            .role(UserRole.TENANT_ADMIN)
            .build();

        assertThat(adminUserTenant.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(tenantAdminUserTenant.getRole()).isEqualTo(UserRole.TENANT_ADMIN);
    }

    @Test
    @DisplayName("Should record first login when no previous login exists")
    void shouldRecordFirstLoginWhenNoPreviousLoginExists() {
        LocalDateTime beforeLogin = LocalDateTime.now().minusSeconds(1);

        userTenant.recordLogin();

        assertThat(userTenant.getFirstLoginAt()).isNotNull();
        assertThat(userTenant.getFirstLoginAt()).isAfter(beforeLogin);
        assertThat(userTenant.getLastLoginAt()).isNotNull();
        assertThat(userTenant.getLastLoginAt()).isEqualTo(userTenant.getFirstLoginAt());
    }

    @Test
    @DisplayName("Should update last login without changing first login")
    void shouldUpdateLastLoginWithoutChangingFirstLogin() {
        userTenant.recordLogin();
        LocalDateTime firstLogin = userTenant.getFirstLoginAt();

        // Wait a bit and record another login
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        userTenant.recordLogin();

        assertThat(userTenant.getFirstLoginAt()).isEqualTo(firstLogin);
        assertThat(userTenant.getLastLoginAt()).isAfter(firstLogin);
    }

    @Test
    @DisplayName("Should support 2FA configuration per tenant")
    void shouldSupport2FAConfigurationPerTenant() {
        userTenant.setTwoFaEnabled(true);
        userTenant.setTwoFaSecret("secret123");

        assertThat(userTenant.getTwoFaEnabled()).isTrue();
        assertThat(userTenant.getTwoFaSecret()).isEqualTo("secret123");
    }

    @Test
    @DisplayName("Should support deactivating user-tenant relationship")
    void shouldSupportDeactivatingUserTenantRelationship() {
        userTenant.setIsActive(false);
        assertThat(userTenant.getIsActive()).isFalse();
    }
}
