package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * User entity representing a user account in the system.
 * Users can belong to multiple tenants through UserTenant relationship.
 */
@Entity
@Table(name = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uid;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "email_verified", nullable = false)
    @Builder.Default
    private Boolean emailVerified = false;

    @Column(name = "password_hash", length = 255)
    private String passwordHash; // Nullable for OAuth-only users

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "is_deleted", nullable = false)
    @Builder.Default
    private Boolean isDeleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    /**
     * Bumped by "logout from all devices". Embedded as the {@code tv} claim of every access
     * token; the authentication filter rejects tokens whose claim doesn't match the current
     * column value.
     */
    @Column(name = "token_version", nullable = false)
    @Builder.Default
    private Integer tokenVersion = 0;

    /** S3 object key of this user's avatar (global across tenants). Null = no avatar. */
    @Column(name = "avatar_key", columnDefinition = "TEXT")
    private String avatarKey;

    /** Stored content-type of the avatar object; used to serve/build the correct URL. */
    @Column(name = "avatar_content_type", length = 100)
    private String avatarContentType;

    /** When the avatar was last changed; used as a cache-busting query param on the URL. */
    @Column(name = "avatar_updated_at")
    private LocalDateTime avatarUpdatedAt;

    @PrePersist
    protected void onCreate() {
        if (uid == null) {
            uid = UUID.randomUUID();
        }
    }

    /**
     * Get full name of the user
     */
    public String getFullName() {
        if (firstName != null && lastName != null) {
            return firstName + " " + lastName;
        } else if (firstName != null) {
            return firstName;
        } else if (lastName != null) {
            return lastName;
        }
        return email;
    }
}
