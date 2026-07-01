package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.TenantCookieOrigin;

import java.util.List;

@Repository
public interface TenantCookieOriginRepository extends JpaRepository<TenantCookieOrigin, Long> {

    List<TenantCookieOrigin> findByTenant(Tenant tenant);

    boolean existsByTenantAndOrigin(Tenant tenant, String origin);
}
