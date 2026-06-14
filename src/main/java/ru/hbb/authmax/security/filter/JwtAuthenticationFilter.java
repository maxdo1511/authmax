package ru.hbb.authmax.security.filter;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.security.TenantContext;
import ru.hbb.authmax.security.TokenVersionService;
import ru.hbb.authmax.service.auth.JwtService;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Validates a Bearer JWT and populates the SecurityContext with an {@link AuthmaxPrincipal}.
 * Invalid tokens are silently ignored — the security chain will reject the request later if the
 * target endpoint required authentication.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final TokenVersionService tokenVersionService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(AUTH_HEADER);
        if (header != null && header.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            try {
                Claims claims = jwtService.validateToken(token);
                String role = claims.get("role", String.class);
                String tenantKey = claims.get("tenant", String.class);
                String subject = claims.getSubject();

                // Tokens for regular users must match the current token_version in DB.
                // SUPER_ADMIN tokens are self-contained and bypass this check (no user row).
                if (!"SUPER_ADMIN".equals(role)) {
                    Integer claimedVersion = claims.get("tv", Integer.class);
                    if (claimedVersion == null
                            || !tokenVersionService.matches(UUID.fromString(subject), claimedVersion)) {
                        log.debug("Rejecting JWT with stale token_version for sub={}", subject);
                        chain.doFilter(request, response);
                        return;
                    }
                }

                AuthmaxPrincipal principal = AuthmaxPrincipal.builder()
                        .type(AuthmaxPrincipal.Type.USER)
                        .subject(subject)
                        .email(claims.get("email", String.class))
                        .tenantKey(tenantKey)
                        .role(role)
                        .build();

                AbstractAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        principal,
                        token,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))
                );
                SecurityContextHolder.getContext().setAuthentication(auth);

                if (tenantKey != null && !tenantKey.isBlank()) {
                    TenantContext.set(tenantKey);
                }
            } catch (Exception e) {
                log.debug("JWT validation failed: {}", e.getMessage());
            }
        }
        chain.doFilter(request, response);
    }
}
