package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * UserTenant entity representing the many-to-many relationship between User and Tenant.
 * Contains additional attributes like role, 2FA settings, and login history per tenant.
 */
@Entity
@Table(name = "user_tenants", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "tenant_id"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserTenant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private UserRole role = UserRole.USER;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "first_login_at")
    private LocalDateTime firstLoginAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    // ===== 2FA Settings (per tenant) =====

    @Column(name = "two_fa_enabled", nullable = false)
    @Builder.Default
    private Boolean twoFaEnabled = false;

    @Column(name = "two_fa_secret", length = 255)
    private String twoFaSecret;

    /**
     * Record login for this user-tenant relationship
     */
    public void recordLogin() {
        LocalDateTime now = LocalDateTime.now();
        if (firstLoginAt == null) {
            firstLoginAt = now;
        }
        lastLoginAt = now;
    }
}
