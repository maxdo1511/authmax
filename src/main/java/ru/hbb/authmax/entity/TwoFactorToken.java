package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Email-based 2FA challenge token.
 * On login with 2FA enabled we create a code (sent via email) and return its UUID as challengeId.
 */
@Entity
@Table(name = "two_factor_tokens")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TwoFactorToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    /**
     * Random challenge identifier returned to the client. Persisted in a dedicated column
     * so the short numeric `code` doesn't have to be globally unique.
     */
    @Column(name = "challenge_id", nullable = false, unique = true, length = 64)
    private String challengeId;

    @Column(nullable = false, length = 10)
    private String code;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "is_verified", nullable = false)
    @Builder.Default
    private Boolean isVerified = false;

    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    public boolean isValid() {
        return !Boolean.TRUE.equals(isVerified) && !isExpired();
    }

    public void markVerified() {
        this.isVerified = true;
        this.verifiedAt = LocalDateTime.now();
    }

    public static String generateChallengeId() {
        return UUID.randomUUID().toString();
    }
}
