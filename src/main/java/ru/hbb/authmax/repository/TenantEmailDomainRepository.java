package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.TenantEmailDomain;

import java.util.List;
import java.util.Optional;

@Repository
public interface TenantEmailDomainRepository extends JpaRepository<TenantEmailDomain, Long> {

    List<TenantEmailDomain> findByTenant(Tenant tenant);

    boolean existsByTenantAndDomain(Tenant tenant, String domain);

    Optional<TenantEmailDomain> findByTenantAndDomain(Tenant tenant, String domain);

    long countByTenant(Tenant tenant);
}
