package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.OAuthProvider;
import ru.hbb.authmax.entity.Tenant;

import java.util.List;
import java.util.Optional;

@Repository
public interface OAuthProviderRepository extends JpaRepository<OAuthProvider, Long> {

    Optional<OAuthProvider> findByTenantAndProviderName(Tenant tenant, String providerName);

    List<OAuthProvider> findAllByTenant(Tenant tenant);
}
