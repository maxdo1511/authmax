package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * One allowed email domain for a tenant. Used to gate account creation when the tenant's
 * {@link RegistrationMode} is {@code DOMAIN_WHITELIST} and to drive auto-join by domain.
 * Domain is stored normalized (lowercase, no leading {@code @}).
 */
@Entity
@Table(name = "tenant_email_domains", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"tenant_id", "domain"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantEmailDomain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 255)
    private String domain;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
