package ru.hbb.authmax.service.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.hbb.authmax.config.JwtConfig;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.entity.UserTenant;
import ru.hbb.authmax.exception.InvalidTokenException;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Service for JWT token generation and validation
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JwtService {

    private final JwtConfig jwtConfig;

    /**
     * Generate access token for user
     */
    public String generateAccessToken(User user, UserTenant userTenant) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", user.getEmail());
        claims.put("tenant", userTenant.getTenant().getTenantKey());
        claims.put("role", userTenant.getRole().name());
        claims.put("tv", user.getTokenVersion() == null ? 0 : user.getTokenVersion());

        // Per-tenant access TTL override (symmetric with the refresh-token override applied in
        // AuthenticationService); fall back to the global app.jwt.access-ttl when unset.
        Integer tenantTtlSeconds = userTenant.getTenant().getJwtAccessTtlSeconds();
        long ttlMillis = tenantTtlSeconds != null
                ? tenantTtlSeconds * 1000L
                : jwtConfig.getAccessTtlMillis();

        return createToken(claims, user.getUid().toString(), ttlMillis);
    }

    /**
     * Generate a token without a tenant or backing user. Used for SUPER_ADMIN sessions on
     * the static admin UI.
     */
    public String generateSuperAdminToken(String subject, long ttlMillis) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", "SUPER_ADMIN");
        return createToken(claims, subject, ttlMillis);
    }

    /**
     * Opaque state token round-tripped through the OAuth provider. Carries enough context to
     * resume the flow in /callback (tenant, provider, post-login redirect) plus a nonce.
     */
    public String generateOAuthState(String tenantKey, String providerName,
                                     String postLoginRedirect, long ttlMillis) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("tenant", tenantKey);
        claims.put("provider", providerName);
        claims.put("redirect", postLoginRedirect);
        claims.put("nonce", java.util.UUID.randomUUID().toString());
        claims.put("purpose", "oauth-state");
        return createToken(claims, "oauth-state", ttlMillis);
    }

    /**
     * Generate refresh token (random string, not JWT)
     */
    public String generateRefreshToken() {
        // Generate random 64-character string
        return java.util.UUID.randomUUID().toString().replace("-", "") +
               java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * Validate JWT token and extract claims
     */
    public Claims validateToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            log.error("JWT validation failed: {}", e.getMessage());
            throw new InvalidTokenException("Invalid or expired token");
        }
    }

    /**
     * Extract user UID from token
     */
    public String extractUserUid(String token) {
        return validateToken(token).getSubject();
    }

    /**
     * Extract email from token
     */
    public String extractEmail(String token) {
        return validateToken(token).get("email", String.class);
    }

    /**
     * Extract tenant key from token
     */
    public String extractTenantKey(String token) {
        return validateToken(token).get("tenant", String.class);
    }

    /**
     * Extract role from token
     */
    public String extractRole(String token) {
        return validateToken(token).get("role", String.class);
    }

    /**
     * Check if token is expired
     */
    public boolean isTokenExpired(String token) {
        try {
            Claims claims = validateToken(token);
            return claims.getExpiration().before(new Date());
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * Create JWT token with claims
     */
    private String createToken(Map<String, Object> claims, String subject, long ttlMillis) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + ttlMillis);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .setIssuer("authmax-service")
                .signWith(getSigningKey(), SignatureAlgorithm.HS512)
                .compact();
    }

    /**
     * Derive a HS512-sized (64-byte) signing key from the configured secret. Hashing with
     * SHA-512 lets the operator supply a secret of any length without crashing the JWT
     * signer; the resulting key is always exactly the algorithm's recommended size.
     *
     * IMPORTANT: the secret itself must still be high-entropy. SHA-512 doesn't add entropy,
     * it only stretches the bytes — a guessable secret remains guessable.
     */
    private SecretKey getSigningKey() {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-512")
                    .digest(jwtConfig.getSecret().getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(hash, "HmacSHA512");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to derive JWT signing key", e);
        }
    }
}
