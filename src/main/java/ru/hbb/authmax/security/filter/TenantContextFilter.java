package ru.hbb.authmax.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.hbb.authmax.security.TenantContext;

import java.io.IOException;

/**
 * Reads the tenant key from the {@code X-Tenant-Key} header (if present) and stores it in
 * {@link TenantContext}. JwtAuthenticationFilter may override it from the JWT claim later in the
 * chain. The context is always cleared after the request.
 *
 * Public endpoints (login/register) carry the tenant key in the request body, not the header —
 * those flows set the context themselves where needed.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class TenantContextFilter extends OncePerRequestFilter {

    public static final String TENANT_HEADER = "X-Tenant-Key";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            String header = request.getHeader(TENANT_HEADER);
            if (header != null && !header.isBlank()) {
                TenantContext.set(header.trim());
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
