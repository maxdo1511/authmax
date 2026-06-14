package ru.hbb.authmax.security;

/**
 * ThreadLocal holder for the current tenant key.
 * Populated by {@code TenantContextFilter} for every authenticated request, then read by services
 * that need to enforce tenant isolation. Must be cleared at the end of the request.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(String tenantKey) {
        CURRENT.set(tenantKey);
    }

    public static String get() {
        return CURRENT.get();
    }

    public static String require() {
        String key = CURRENT.get();
        if (key == null) {
            throw new IllegalStateException("Tenant context is not set for current request");
        }
        return key;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
