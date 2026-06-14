package ru.hbb.authmax.security.filter;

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
import ru.hbb.authmax.config.ApiKeyProperties;
import ru.hbb.authmax.entity.ApiKey;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.security.TenantContext;
import ru.hbb.authmax.service.apikey.ApiKeyService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Authenticates service-to-service callers by their {@code X-API-Key} header. Sets a
 * {@link AuthmaxPrincipal} of type API_KEY with role SERVICE and the key's scopes as authorities.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private final ApiKeyService apiKeyService;
    private final ApiKeyProperties properties;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String key = request.getHeader(properties.getHeader());
        if (key != null && !key.isBlank()
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            Optional<ApiKey> validated = apiKeyService.validate(key);
            if (validated.isPresent()) {
                ApiKey apiKey = validated.get();
                String tenantKey = apiKey.getTenant().getTenantKey();

                AuthmaxPrincipal principal = AuthmaxPrincipal.builder()
                        .type(AuthmaxPrincipal.Type.API_KEY)
                        .subject(apiKey.getKeyPrefix())
                        .tenantKey(tenantKey)
                        .role("SERVICE")
                        .scopes(apiKey.getScopes())
                        .build();

                List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                authorities.add(new SimpleGrantedAuthority("ROLE_SERVICE"));
                if (apiKey.getScopes() != null) {
                    apiKey.getScopes().forEach(s -> authorities.add(new SimpleGrantedAuthority("SCOPE_" + s)));
                }

                AbstractAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        principal, key, authorities);
                SecurityContextHolder.getContext().setAuthentication(auth);
                TenantContext.set(tenantKey);
            } else {
                log.debug("Invalid API key presented");
            }
        }
        chain.doFilter(request, response);
    }
}
