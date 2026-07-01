package ru.hbb.authmax.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.hbb.authmax.config.CookieProperties;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.repository.TenantCookieOriginRepository;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.security.AuthmaxPrincipal;

import java.io.IOException;
import java.util.Set;

/**
 * CSRF protection for cookie-authenticated requests.
 *
 * <p>Cookies are attached by the browser automatically, so a state-changing request authenticated
 * purely by cookie could be forged by another site. We defend by requiring the request's
 * {@code Origin} (falling back to {@code Referer}) to match one of the tenant's registered cookie
 * origins. {@code SameSite=Strict} on the cookies is the first line of defense; this is the second.
 *
 * <p>Requests authenticated via the {@code Authorization} header are exempt — an attacker's site
 * cannot set that header cross-origin. Safe methods (GET/HEAD/OPTIONS) are exempt too.
 *
 * <p>Runs after {@link JwtAuthenticationFilter} so the principal (and thus the tenant) is known.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CookieCsrfFilter extends OncePerRequestFilter {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final CookieProperties cookieProperties;
    private final TenantRepository tenantRepository;
    private final TenantCookieOriginRepository cookieOriginRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!cookieProperties.isCsrfProtection()
                || SAFE_METHODS.contains(request.getMethod())
                || !Boolean.TRUE.equals(request.getAttribute(JwtAuthenticationFilter.AUTH_VIA_COOKIE))) {
            chain.doFilter(request, response);
            return;
        }

        String tenantKey = currentTenantKey();
        if (tenantKey == null) {
            chain.doFilter(request, response);
            return;
        }

        String origin = originOf(request);
        if (origin == null || !isAllowedOrigin(tenantKey, origin)) {
            log.warn("Blocking cookie-auth {} {} — origin '{}' not allowed for tenant '{}'",
                    request.getMethod(), request.getRequestURI(), origin, tenantKey);
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF origin check failed");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isAllowedOrigin(String tenantKey, String origin) {
        Tenant tenant = tenantRepository.findByTenantKey(tenantKey).orElse(null);
        if (tenant == null) {
            return false;
        }
        return cookieOriginRepository.existsByTenantAndOrigin(tenant, origin);
    }

    private String currentTenantKey() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthmaxPrincipal p) {
            return p.getTenantKey();
        }
        return null;
    }

    /** Normalized origin (scheme://host[:port]) from the Origin header, or derived from Referer. */
    private String originOf(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            return stripTrailingSlash(origin);
        }
        String referer = request.getHeader("Referer");
        if (referer == null || referer.isBlank()) {
            return null;
        }
        try {
            java.net.URI uri = java.net.URI.create(referer);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) {
                return null;
            }
            int port = uri.getPort();
            return port == -1 ? scheme + "://" + host : scheme + "://" + host + ":" + port;
        } catch (Exception e) {
            return null;
        }
    }

    private static String stripTrailingSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
