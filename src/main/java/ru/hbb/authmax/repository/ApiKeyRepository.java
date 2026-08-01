package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.ApiKey;
import ru.hbb.authmax.entity.Tenant;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    Optional<ApiKey> findByKeyHash(String keyHash);

    // JOIN FETCH the tenant so it is initialized within the query's session — the
    // ApiKeyAuthenticationFilter reads apiKey.getTenant().getTenantKey() after the
    // @Transactional validate() has closed the session, which otherwise throws
    // LazyInitializationException and fails all token validation.
    @Query("SELECT ak FROM ApiKey ak JOIN FETCH ak.tenant WHERE ak.keyHash = :hash AND ak.isActive = true " +
           "AND (ak.expiresAt IS NULL OR ak.expiresAt > :now)")
    Optional<ApiKey> findValidByKeyHash(@Param("hash") String hash, @Param("now") LocalDateTime now);

    List<ApiKey> findAllByTenant(Tenant tenant);

    @Modifying
    @Query("UPDATE ApiKey ak SET ak.lastUsedAt = :now WHERE ak.id = :id")
    void touchLastUsed(@Param("id") Long id, @Param("now") LocalDateTime now);
}
