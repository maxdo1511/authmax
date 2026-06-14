package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.Tenant;

import java.util.Optional;

@Repository
public interface TenantRepository extends JpaRepository<Tenant, Long> {

    /**
     * Find tenant by tenant key
     */
    Optional<Tenant> findByTenantKey(String tenantKey);

    /**
     * Find active tenant by tenant key
     */
    @Query("SELECT t FROM Tenant t WHERE t.tenantKey = :tenantKey AND t.isActive = true")
    Optional<Tenant> findActiveByTenantKey(@Param("tenantKey") String tenantKey);

    /**
     * Check if tenant key exists
     */
    boolean existsByTenantKey(String tenantKey);

    /**
     * Check if active tenant exists by key
     */
    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END FROM Tenant t " +
           "WHERE t.tenantKey = :tenantKey AND t.isActive = true")
    boolean existsActiveByTenantKey(@Param("tenantKey") String tenantKey);

    long countByIsActiveTrue();
}
