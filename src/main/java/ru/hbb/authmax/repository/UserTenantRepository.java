package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.UserTenant;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserTenantRepository extends JpaRepository<UserTenant, Long> {

    /**
     * Find active UserTenant relationship by User and Tenant entities
     */
    Optional<UserTenant> findByUserAndTenantAndIsActiveTrue(User user, Tenant tenant);

    /**
     * Find UserTenant relationship by user ID and tenant ID
     */
    @Query("SELECT ut FROM UserTenant ut WHERE ut.user.id = :userId AND ut.tenant.id = :tenantId")
    Optional<UserTenant> findByUserIdAndTenantId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    /**
     * Find active UserTenant relationship
     */
    @Query("SELECT ut FROM UserTenant ut WHERE ut.user.id = :userId AND ut.tenant.id = :tenantId AND ut.isActive = true")
    Optional<UserTenant> findActiveByUserIdAndTenantId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    /**
     * Find all tenants for a user
     */
    @Query("SELECT ut FROM UserTenant ut WHERE ut.user.id = :userId")
    List<UserTenant> findAllByUserId(@Param("userId") Long userId);

    /**
     * Find all active tenants for a user
     */
    @Query("SELECT ut FROM UserTenant ut WHERE ut.user.id = :userId AND ut.isActive = true")
    List<UserTenant> findAllActiveByUserId(@Param("userId") Long userId);

    /**
     * Find all users for a tenant
     */
    @Query("SELECT ut FROM UserTenant ut WHERE ut.tenant.id = :tenantId")
    List<UserTenant> findAllByTenantId(@Param("tenantId") Long tenantId);

    /**
     * Find all active users for a tenant
     */
    @Query("SELECT ut FROM UserTenant ut WHERE ut.tenant.id = :tenantId AND ut.isActive = true")
    List<UserTenant> findAllActiveByTenantId(@Param("tenantId") Long tenantId);

    /**
     * Check if user has access to tenant
     */
    @Query("SELECT CASE WHEN COUNT(ut) > 0 THEN true ELSE false END FROM UserTenant ut " +
           "WHERE ut.user.id = :userId AND ut.tenant.id = :tenantId AND ut.isActive = true")
    boolean existsActiveByUserIdAndTenantId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);
}
