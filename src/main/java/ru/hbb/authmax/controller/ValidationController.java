package ru.hbb.authmax.controller;

import io.jsonwebtoken.Claims;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.hbb.authmax.dto.request.validation.ValidateTokenRequest;
import ru.hbb.authmax.dto.response.validation.ValidateTokenResponse;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.security.TokenVersionService;
import ru.hbb.authmax.service.auth.JwtService;
import ru.hbb.authmax.service.avatar.AvatarService;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Token validation endpoint for client applications.
 * Caller authenticates with an API key (X-API-Key); the response tells them whether the
 * JWT belongs to a real user of the calling tenant.
 */
@RestController
@RequestMapping("/api/v1/validate")
@RequiredArgsConstructor
@Slf4j
public class ValidationController {

    private final JwtService jwtService;
    private final TokenVersionService tokenVersionService;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final AvatarService avatarService;

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_validate_token') or hasRole('SERVICE')")
    public ResponseEntity<ValidateTokenResponse> validate(@Valid @RequestBody ValidateTokenRequest request) {
        AuthmaxPrincipal caller = (AuthmaxPrincipal) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();
        String callerTenant = caller.getTenantKey();

        Claims claims;
        try {
            claims = jwtService.validateToken(request.getToken());
        } catch (Exception e) {
            return ResponseEntity.ok(ValidateTokenResponse.invalid("invalid_or_expired"));
        }

        String tokenTenant = claims.get("tenant", String.class);
        String requestedTenant = request.getTenantKey() != null && !request.getTenantKey().isBlank()
                ? request.getTenantKey()
                : callerTenant;

        if (requestedTenant != null && !requestedTenant.equals(tokenTenant)) {
            return ResponseEntity.ok(ValidateTokenResponse.invalid("tenant_mismatch"));
        }
        if (callerTenant != null && !callerTenant.equals(tokenTenant)) {
            return ResponseEntity.ok(ValidateTokenResponse.invalid("cross_tenant_validation_denied"));
        }

        // Reject tokens that survived a logout-all on the originating user.
        Integer claimedVersion = claims.get("tv", Integer.class);
        if (claimedVersion == null
                || !tokenVersionService.matches(UUID.fromString(claims.getSubject()), claimedVersion)) {
            return ResponseEntity.ok(ValidateTokenResponse.invalid("revoked"));
        }

        User user = userRepository.findActiveByUid(UUID.fromString(claims.getSubject())).orElse(null);
        if (user == null) {
            return ResponseEntity.ok(ValidateTokenResponse.invalid("user_not_found"));
        }

        String role = claims.get("role", String.class);
        String avatarUrl = resolveAvatarUrl(user, tokenTenant);
        return ResponseEntity.ok(ValidateTokenResponse.builder()
                .valid(true)
                .userUid(claims.getSubject())
                // Read mutable profile data from the database rather than an old JWT claim.
                .email(user.getEmail())
                .emailVerified(Boolean.TRUE.equals(user.getEmailVerified()))
                .tenantKey(tokenTenant)
                .roles(role != null ? List.of(role) : List.of())
                .avatarUrl(avatarUrl)
                .expiresAt(claims.getExpiration() == null ? null
                        : Instant.ofEpochMilli(claims.getExpiration().getTime())
                                .atZone(ZoneId.systemDefault())
                                .toLocalDateTime())
                .build());
    }

    /** Avatar URL for the token's user, or null if none / feature disabled for the tenant. */
    private String resolveAvatarUrl(User user, String tokenTenant) {
        Tenant tenant = tenantRepository.findByTenantKey(tokenTenant).orElse(null);
        if (tenant == null || !avatarService.enabledFor(tenant)) {
            return null;
        }
        return avatarService.urlForUser(user);
    }
}
