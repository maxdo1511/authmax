package ru.hbb.authmax.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.hbb.authmax.entity.User;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Find user by email
     */
    Optional<User> findByEmail(String email);

    /**
     * Find user by UID
     */
    Optional<User> findByUid(UUID uid);

    /**
     * Find active user by email
     */
    @Query("SELECT u FROM User u WHERE u.email = :email AND u.isActive = true AND u.isDeleted = false")
    Optional<User> findActiveByEmail(@Param("email") String email);

    /**
     * Find active user by UID
     */
    @Query("SELECT u FROM User u WHERE u.uid = :uid AND u.isActive = true AND u.isDeleted = false")
    Optional<User> findActiveByUid(@Param("uid") UUID uid);

    /**
     * Check if email exists
     */
    boolean existsByEmail(String email);

    /**
     * Check if email exists for active users
     */
    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u " +
           "WHERE u.email = :email AND u.isActive = true AND u.isDeleted = false")
    boolean existsActiveByEmail(@Param("email") String email);

    @Query("SELECT u.tokenVersion FROM User u WHERE u.uid = :uid")
    Optional<Integer> findTokenVersionByUid(@Param("uid") UUID uid);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE User u SET u.tokenVersion = u.tokenVersion + 1 WHERE u.uid = :uid")
    int bumpTokenVersion(@Param("uid") UUID uid);

    long countByIsDeletedFalse();
}
