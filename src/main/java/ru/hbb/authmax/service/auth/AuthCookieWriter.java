package ru.hbb.authmax.service.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import ru.hbb.authmax.config.CookieProperties;
import ru.hbb.authmax.config.JwtConfig;
import ru.hbb.authmax.dto.response.auth.AuthResponse;
import ru.hbb.authmax.entity.AuthDelivery;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.repository.TenantRepository;

/**
 * Translates an {@link AuthResponse} into Set-Cookie headers for tenants in
 * {@link AuthDelivery#COOKIE} mode. For header-mode tenants every method is a no-op and the
 * tokens stay in the JSON body, preserving the original behaviour.
 *
 * In cookie mode the refresh token is delivered <em>only</em> via an HttpOnly cookie and is
 * stripped from the response body so it can never be read by JavaScript.
 */
@Component
@RequiredArgsConstructor
public class AuthCookieWriter {

    private final CookieProperties props;
    private final TenantRepository tenantRepository;
    private final JwtConfig jwtConfig;

    /** Login / 2FA / OAuth success: set both cookies, hide refresh from the body. */
    public void onAuthSuccess(HttpServletResponse response, AuthResponse auth) {
        Tenant tenant = resolveCookieTenant(auth);
        if (tenant == null) {
            return;
        }
        addCookie(response, props.getAccessCookieName(), auth.getAccessToken(), "/", auth.getExpiresIn());
        addCookie(response, props.getRefreshCookieName(), auth.getRefreshToken(),
                props.getRefreshCookiePath(), refreshTtlSeconds(tenant));
        auth.setRefreshToken(null);
    }

    /** Refresh success: only the access cookie is renewed; refresh cookie is untouched. */
    public void onRefreshSuccess(HttpServletResponse response, AuthResponse auth) {
        Tenant tenant = resolveCookieTenant(auth);
        if (tenant == null) {
            return;
        }
        addCookie(response, props.getAccessCookieName(), auth.getAccessToken(), "/", auth.getExpiresIn());
        auth.setRefreshToken(null);
    }

    /** Whether the given tenant delivers tokens via cookies. */
    public boolean isCookieDelivery(String tenantKey) {
        if (tenantKey == null) {
            return false;
        }
        return tenantRepository.findByTenantKey(tenantKey)
                .map(t -> t.getAuthDelivery() == AuthDelivery.COOKIE)
                .orElse(false);
    }

    /** Logout: expire both cookies. Safe to call regardless of delivery mode. */
    public void clear(HttpServletResponse response) {
        addCookie(response, props.getAccessCookieName(), "", "/", 0);
        addCookie(response, props.getRefreshCookieName(), "", props.getRefreshCookiePath(), 0);
    }

    /**
     * Resolve the refresh token to use: an explicit body value wins; otherwise fall back to the
     * refresh cookie (cookie-mode clients send nothing in the body).
     */
    public String resolveRefreshToken(HttpServletRequest request, String bodyValue) {
        if (bodyValue != null && !bodyValue.isBlank()) {
            return bodyValue;
        }
        return readCookie(request, props.getRefreshCookieName());
    }

    public String readCookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie c : request.getCookies()) {
            if (name.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }

    private Tenant resolveCookieTenant(AuthResponse auth) {
        if (auth == null || auth.getUser() == null || auth.getUser().getTenantKey() == null) {
            return null;
        }
        Tenant tenant = tenantRepository.findByTenantKey(auth.getUser().getTenantKey()).orElse(null);
        if (tenant == null || tenant.getAuthDelivery() != AuthDelivery.COOKIE) {
            return null;
        }
        return tenant;
    }

    private int refreshTtlSeconds(Tenant tenant) {
        return tenant.getJwtRefreshTtlSeconds() != null
                ? tenant.getJwtRefreshTtlSeconds() : jwtConfig.getRefreshTtl();
    }

    private void addCookie(HttpServletResponse response, String name, String value,
                           String path, int maxAgeSeconds) {
        ResponseCookie.ResponseCookieBuilder b = ResponseCookie.from(name, value == null ? "" : value)
                .httpOnly(true)
                .secure(props.isSecure())
                .sameSite(props.getSameSite())
                .path(path)
                .maxAge(maxAgeSeconds);
        if (props.getDomain() != null && !props.getDomain().isBlank()) {
            b.domain(props.getDomain());
        }
        response.addHeader("Set-Cookie", b.build().toString());
    }
}
