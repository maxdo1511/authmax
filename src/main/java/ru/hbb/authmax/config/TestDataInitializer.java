package ru.hbb.authmax.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.UserRole;
import ru.hbb.authmax.entity.UserTenant;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;
import ru.hbb.authmax.repository.UserTenantRepository;
import ru.hbb.authmax.service.auth.PasswordService;

/**
 * Test data initializer for development and testing
 * Creates sample users and tenants
 */
@Configuration
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class TestDataInitializer {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final UserTenantRepository userTenantRepository;
    private final PasswordService passwordService;

    @Bean
    public CommandLineRunner initTestData() {
        return args -> {
            log.info("Initializing test data...");

            // Check if default tenant exists
            Tenant defaultTenant = tenantRepository.findByTenantKey("default")
                    .orElseThrow(() -> new RuntimeException("Default tenant not found. Run Flyway migrations first."));

            // Create test user if not exists
            if (!userRepository.existsByEmail("test@example.com")) {
                User testUser = User.builder()
                        .email("test@example.com")
                        .passwordHash(passwordService.hashPassword("SecurePass123"))
                        .firstName("Test")
                        .lastName("User")
                        .emailVerified(true)
                        .isActive(true)
                        .isDeleted(false)
                        .build();
                testUser = userRepository.save(testUser);
                log.info("Created test user: test@example.com / SecurePass123");

                // Create user-tenant relationship
                UserTenant userTenant = UserTenant.builder()
                        .user(testUser)
                        .tenant(defaultTenant)
                        .role(UserRole.USER)
                        .isActive(true)
                        .twoFaEnabled(false)
                        .build();
                userTenantRepository.save(userTenant);
                log.info("Created user-tenant relationship for test user");
            }

            // Create admin user if not exists
            if (!userRepository.existsByEmail("admin@example.com")) {
                User adminUser = User.builder()
                        .email("admin@example.com")
                        .passwordHash(passwordService.hashPassword("AdminPass123"))
                        .firstName("Admin")
                        .lastName("User")
                        .emailVerified(true)
                        .isActive(true)
                        .isDeleted(false)
                        .build();
                adminUser = userRepository.save(adminUser);
                log.info("Created admin user: admin@example.com / AdminPass123");

                // Create user-tenant relationship with TENANT_ADMIN role
                UserTenant adminUserTenant = UserTenant.builder()
                        .user(adminUser)
                        .tenant(defaultTenant)
                        .role(UserRole.TENANT_ADMIN)
                        .isActive(true)
                        .twoFaEnabled(false)
                        .build();
                userTenantRepository.save(adminUserTenant);
                log.info("Created user-tenant relationship for admin user with TENANT_ADMIN role");
            }

            log.info("Test data initialization completed");
        };
    }
}
