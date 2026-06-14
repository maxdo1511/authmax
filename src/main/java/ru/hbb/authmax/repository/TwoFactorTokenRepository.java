package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.TwoFactorToken;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface TwoFactorTokenRepository extends JpaRepository<TwoFactorToken, Long> {

    Optional<TwoFactorToken> findByChallengeId(String challengeId);

    @Modifying
    @Query("UPDATE TwoFactorToken t SET t.isVerified = true, t.verifiedAt = :now " +
           "WHERE t.user.id = :userId AND t.isVerified = false")
    int invalidateAllForUser(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM TwoFactorToken t WHERE t.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}
