package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.OAuthConnection;

import java.util.List;
import java.util.Optional;

@Repository
public interface OAuthConnectionRepository extends JpaRepository<OAuthConnection, Long> {

    @Query("SELECT c FROM OAuthConnection c " +
           "WHERE c.provider = :provider AND c.providerUserId = :providerUserId AND c.tenant.id = :tenantId")
    Optional<OAuthConnection> findByProviderAndProviderUserIdAndTenantId(
            @Param("provider") String provider,
            @Param("providerUserId") String providerUserId,
            @Param("tenantId") Long tenantId);

    @Query("SELECT c FROM OAuthConnection c WHERE c.user.id = :userId")
    List<OAuthConnection> findAllByUserId(@Param("userId") Long userId);
}
