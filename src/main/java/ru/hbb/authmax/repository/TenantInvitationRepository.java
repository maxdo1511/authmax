package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.TenantInvitation;

import java.util.List;
import java.util.Optional;

@Repository
public interface TenantInvitationRepository extends JpaRepository<TenantInvitation, Long> {

    Optional<TenantInvitation> findByToken(String token);

    List<TenantInvitation> findByTenant(Tenant tenant);

    Optional<TenantInvitation> findFirstByTenantAndEmailAndStatus(
            Tenant tenant, String email, TenantInvitation.Status status);
}
