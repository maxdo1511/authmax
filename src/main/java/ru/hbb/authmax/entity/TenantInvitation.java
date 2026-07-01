package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * An admin-issued invitation to join a tenant. Required to register when the tenant's
 * {@link RegistrationMode} is {@code INVITE_ONLY}. Accepting an invite pre-verifies the email
 * (the admin vouched for it) and grants the embedded role.
 */
@Entity
@Table(name = "tenant_invitations")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantInvitation {

    public enum Status {
        PENDING,
        ACCEPTED,
        REVOKED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private UserRole role = UserRole.USER;

    @Column(nullable = false, length = 255, unique = true)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.PENDING;

    @Column(name = "invited_by", length = 255)
    private String invitedBy;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Pending and not yet expired. */
    public boolean isUsable() {
        return status == Status.PENDING && expiresAt.isAfter(LocalDateTime.now());
    }

    public void accept() {
        this.status = Status.ACCEPTED;
        this.acceptedAt = LocalDateTime.now();
    }
}
