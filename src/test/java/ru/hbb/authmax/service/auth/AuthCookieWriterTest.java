package ru.hbb.authmax.service.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import ru.hbb.authmax.config.CookieProperties;
import ru.hbb.authmax.config.JwtConfig;
import ru.hbb.authmax.dto.response.auth.AuthResponse;
import ru.hbb.authmax.entity.AuthDelivery;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.repository.TenantRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthCookieWriter Tests")
class AuthCookieWriterTest {

    @Mock
    private TenantRepository tenantRepository;

    private final CookieProperties props = new CookieProperties();
    private final JwtConfig jwtConfig = new JwtConfig();

    private AuthCookieWriter writer() {
        return new AuthCookieWriter(props, tenantRepository, jwtConfig);
    }

    private AuthResponse authResponse(String tenantKey) {
        return AuthResponse.builder()
                .accessToken("access-jwt")
                .refreshToken("refresh-secret")
                .expiresIn(900)
                .tokenType("Bearer")
                .user(AuthResponse.UserInfo.builder().email("u@e.com").tenantKey(tenantKey).build())
                .build();
    }

    private void mockTenant(String key, AuthDelivery delivery) {
        Tenant t = Tenant.builder().tenantKey(key).authDelivery(delivery)
                .jwtRefreshTtlSeconds(2592000).build();
        lenient().when(tenantRepository.findByTenantKey(key)).thenReturn(Optional.of(t));
    }

    @Test
    @DisplayName("HEADER-mode tenant: no cookies set, refresh stays in body")
    void headerModeLeavesBody() {
        mockTenant("header-app", AuthDelivery.HEADER);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthResponse auth = authResponse("header-app");

        writer().onAuthSuccess(response, auth);

        assertThat(response.getHeaders("Set-Cookie")).isEmpty();
        assertThat(auth.getRefreshToken()).isEqualTo("refresh-secret");
    }

    @Test
    @DisplayName("COOKIE-mode tenant: HttpOnly cookies set, refresh stripped from body")
    void cookieModeSetsCookies() {
        mockTenant("cookie-app", AuthDelivery.COOKIE);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthResponse auth = authResponse("cookie-app");

        writer().onAuthSuccess(response, auth);

        List<String> cookies = response.getHeaders("Set-Cookie");
        assertThat(cookies).anyMatch(c -> c.startsWith(props.getAccessCookieName() + "=access-jwt"));
        assertThat(cookies).anyMatch(c -> c.startsWith(props.getRefreshCookieName() + "=refresh-secret"));
        assertThat(cookies).allMatch(c -> c.contains("HttpOnly"));
        // refresh token must not leak into the JSON body in cookie mode
        assertThat(auth.getRefreshToken()).isNull();
        assertThat(auth.getAccessToken()).isEqualTo("access-jwt");
    }

    @Test
    @DisplayName("clear() expires both cookies")
    void clearExpiresCookies() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        writer().clear(response);

        List<String> cookies = response.getHeaders("Set-Cookie");
        assertThat(cookies).hasSize(2);
        assertThat(cookies).allMatch(c -> c.contains("Max-Age=0"));
    }

    @Test
    @DisplayName("resolveRefreshToken prefers the body value, falls back to the cookie")
    void resolveRefreshToken() {
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setCookies(new jakarta.servlet.http.Cookie(props.getRefreshCookieName(), "from-cookie"));

        assertThat(writer().resolveRefreshToken(request, "from-body")).isEqualTo("from-body");
        assertThat(writer().resolveRefreshToken(request, null)).isEqualTo("from-cookie");
        assertThat(writer().resolveRefreshToken(request, "   ")).isEqualTo("from-cookie");
    }

    @Test
    @DisplayName("isCookieDelivery reflects the tenant's delivery mode")
    void isCookieDelivery() {
        mockTenant("cookie-app", AuthDelivery.COOKIE);
        mockTenant("header-app", AuthDelivery.HEADER);

        assertThat(writer().isCookieDelivery("cookie-app")).isTrue();
        assertThat(writer().isCookieDelivery("header-app")).isFalse();
        assertThat(writer().isCookieDelivery(null)).isFalse();
    }
}
