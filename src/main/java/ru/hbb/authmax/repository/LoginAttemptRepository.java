package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.LoginAttempt;

import java.time.LocalDateTime;

@Repository
public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {

    @Query("SELECT COUNT(a) FROM LoginAttempt a WHERE a.email = :email AND a.tenant.id = :tenantId " +
           "AND a.success = false AND a.attemptedAt > :since")
    long countRecentFailures(@Param("email") String email,
                             @Param("tenantId") Long tenantId,
                             @Param("since") LocalDateTime since);
}
