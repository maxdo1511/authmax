package ru.hbb.authmax.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.UserRole;
import ru.hbb.authmax.entity.UserTenant;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UserTenantRepository Integration Tests")
class UserTenantRepositoryTest extends BaseIntegrationTest {

    private User user1;
    private User user2;
    private Tenant tenant1;
    private Tenant tenant2;

    @BeforeEach
    void setUpTestData() {
        user1 = User.builder()
            .email("user1@example.com")
            .build();
        user1 = userRepository.save(user1);

        user2 = User.builder()
            .email("user2@example.com")
            .build();
        user2 = userRepository.save(user2);

        tenant1 = Tenant.builder()
            .tenantKey("app1")
            .name("App 1")
            .build();
        tenant1 = tenantRepository.save(tenant1);

        tenant2 = Tenant.builder()
            .tenantKey("app2")
            .name("App 2")
            .build();
        tenant2 = tenantRepository.save(tenant2);
    }

    @Test
    @DisplayName("Should create and find user-tenant relationship")
    void shouldCreateAndFindUserTenantRelationship() {
        UserTenant userTenant = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .role(UserRole.USER)
            .build();

        userTenant = userTenantRepository.save(userTenant);

        Optional<UserTenant> found = userTenantRepository.findByUserIdAndTenantId(
            user1.getId(), tenant1.getId()
        );

        assertThat(found).isPresent();
        assertThat(found.get().getUser().getId()).isEqualTo(user1.getId());
        assertThat(found.get().getTenant().getId()).isEqualTo(tenant1.getId());
        assertThat(found.get().getRole()).isEqualTo(UserRole.USER);
    }

    @Test
    @DisplayName("Should find active user-tenant relationship")
    void shouldFindActiveUserTenantRelationship() {
        UserTenant activeRelationship = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .isActive(true)
            .build();
        userTenantRepository.save(activeRelationship);

        UserTenant inactiveRelationship = UserTenant.builder()
            .user(user2)
            .tenant(tenant1)
            .isActive(false)
            .build();
        userTenantRepository.save(inactiveRelationship);

        Optional<UserTenant> foundActive = userTenantRepository.findActiveByUserIdAndTenantId(
            user1.getId(), tenant1.getId()
        );
        Optional<UserTenant> foundInactive = userTenantRepository.findActiveByUserIdAndTenantId(
            user2.getId(), tenant1.getId()
        );

        assertThat(foundActive).isPresent();
        assertThat(foundInactive).isEmpty();
    }

    @Test
    @DisplayName("Should find all tenants for a user")
    void shouldFindAllTenantsForUser() {
        UserTenant ut1 = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .build();
        userTenantRepository.save(ut1);

        UserTenant ut2 = UserTenant.builder()
            .user(user1)
            .tenant(tenant2)
            .build();
        userTenantRepository.save(ut2);

        List<UserTenant> tenants = userTenantRepository.findAllByUserId(user1.getId());

        assertThat(tenants).hasSize(2);
    }

    @Test
    @DisplayName("Should find all active tenants for a user")
    void shouldFindAllActiveTenantsForUser() {
        UserTenant activeUt = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .isActive(true)
            .build();
        userTenantRepository.save(activeUt);

        UserTenant inactiveUt = UserTenant.builder()
            .user(user1)
            .tenant(tenant2)
            .isActive(false)
            .build();
        userTenantRepository.save(inactiveUt);

        List<UserTenant> activeTenants = userTenantRepository.findAllActiveByUserId(user1.getId());

        assertThat(activeTenants).hasSize(1);
        assertThat(activeTenants.get(0).getTenant().getId()).isEqualTo(tenant1.getId());
    }

    @Test
    @DisplayName("Should find all users for a tenant")
    void shouldFindAllUsersForTenant() {
        UserTenant ut1 = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .build();
        userTenantRepository.save(ut1);

        UserTenant ut2 = UserTenant.builder()
            .user(user2)
            .tenant(tenant1)
            .build();
        userTenantRepository.save(ut2);

        List<UserTenant> users = userTenantRepository.findAllByTenantId(tenant1.getId());

        assertThat(users).hasSize(2);
    }

    @Test
    @DisplayName("Should find all active users for a tenant")
    void shouldFindAllActiveUsersForTenant() {
        UserTenant activeUt = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .isActive(true)
            .build();
        userTenantRepository.save(activeUt);

        UserTenant inactiveUt = UserTenant.builder()
            .user(user2)
            .tenant(tenant1)
            .isActive(false)
            .build();
        userTenantRepository.save(inactiveUt);

        List<UserTenant> activeUsers = userTenantRepository.findAllActiveByTenantId(tenant1.getId());

        assertThat(activeUsers).hasSize(1);
        assertThat(activeUsers.get(0).getUser().getId()).isEqualTo(user1.getId());
    }

    @Test
    @DisplayName("Should check if user has access to tenant")
    void shouldCheckIfUserHasAccessToTenant() {
        UserTenant ut = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .isActive(true)
            .build();
        userTenantRepository.save(ut);

        boolean hasAccess = userTenantRepository.existsActiveByUserIdAndTenantId(
            user1.getId(), tenant1.getId()
        );
        boolean noAccess = userTenantRepository.existsActiveByUserIdAndTenantId(
            user2.getId(), tenant1.getId()
        );

        assertThat(hasAccess).isTrue();
        assertThat(noAccess).isFalse();
    }

    @Test
    @DisplayName("Should support different roles")
    void shouldSupportDifferentRoles() {
        UserTenant userRole = UserTenant.builder()
            .user(user1)
            .tenant(tenant1)
            .role(UserRole.USER)
            .build();
        userTenantRepository.save(userRole);

        UserTenant adminRole = UserTenant.builder()
            .user(user2)
            .tenant(tenant1)
            .role(UserRole.TENANT_ADMIN)
            .build();
        userTenantRepository.save(adminRole);

        Optional<UserTenant> foundUser = userTenantRepository.findByUserIdAndTenantId(
            user1.getId(), tenant1.getId()
        );
        Optional<UserTenant> foundAdmin = userTenantRepository.findByUserIdAndTenantId(
            user2.getId(), tenant1.getId()
        );

        assertThat(foundUser.get().getRole()).isEqualTo(UserRole.USER);
        assertThat(foundAdmin.get().getRole()).isEqualTo(UserRole.TENANT_ADMIN);
    }
}
