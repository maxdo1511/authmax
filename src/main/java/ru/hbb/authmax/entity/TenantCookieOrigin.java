package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * A web origin (scheme + host + optional port, e.g. {@code https://app.company.com}) from which
 * this tenant accepts cookie-based authentication. In cookie mode, state-changing requests must
 * carry an {@code Origin} matching one of these entries (CSRF defense).
 */
@Entity
@Table(name = "tenant_cookie_origins", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"tenant_id", "origin"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantCookieOrigin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 255)
    private String origin;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
