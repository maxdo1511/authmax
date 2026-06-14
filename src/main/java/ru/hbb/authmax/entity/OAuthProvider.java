package ru.hbb.authmax.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Per-tenant OAuth2 provider configuration. Loaded by {@code OAuth2Service} on every flow,
 * so updates take effect immediately. URI/scopes fields are nullable — when null we fall back
 * to "well-known" defaults baked into the provider adapter (Yandex/Google/GitHub).
 */
@Entity
@Table(name = "oauth_providers")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthProvider {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "provider_name", nullable = false, length = 50)
    private String providerName;

    @Column(name = "client_id", nullable = false, length = 255)
    private String clientId;

    @Column(name = "client_secret", nullable = false, length = 255)
    private String clientSecret;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "authorization_uri", columnDefinition = "TEXT")
    private String authorizationUri;

    @Column(name = "token_uri", columnDefinition = "TEXT")
    private String tokenUri;

    @Column(name = "user_info_uri", columnDefinition = "TEXT")
    private String userInfoUri;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    private List<String> scopes;
}
