package ru.hbb.authmax.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import ru.hbb.authmax.config.SuperAdminProperties;
import ru.hbb.authmax.dto.request.admin.SuperAdminLoginRequest;
import ru.hbb.authmax.dto.response.admin.*;
import ru.hbb.authmax.dto.response.common.ApiResponse;
import ru.hbb.authmax.entity.AuditLog;
import ru.hbb.authmax.entity.ApiKey;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.UserTenant;
import ru.hbb.authmax.exception.AuthenticationException;
import ru.hbb.authmax.exception.TenantNotFoundException;
import ru.hbb.authmax.repository.*;
import ru.hbb.authmax.service.auth.JwtService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/super")
@RequiredArgsConstructor
@Slf4j
public class SuperAdminController {

    private final SuperAdminProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserTenantRepository userTenantRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<SuperAdminLoginResponse>> login(
            @Valid @RequestBody SuperAdminLoginRequest request) {
        if (!properties.isEnabled()) {
            throw new AuthenticationException("Super-admin is not configured on this server");
        }
        if (!request.getUsername().equals(properties.getUsername())) {
            throw new AuthenticationException("Invalid super-admin credentials");
        }
        boolean passwordOk;
        if (properties.getPasswordHash() != null && !properties.getPasswordHash().isBlank()) {
            passwordOk = passwordEncoder.matches(request.getPassword(), properties.getPasswordHash());
        } else {
            passwordOk = constantTimeEquals(request.getPassword(), properties.getPassword());
        }
        if (!passwordOk) {
            throw new AuthenticationException("Invalid super-admin credentials");
        }
        long ttlMs = properties.getSessionTtlSeconds() * 1000L;
        String token = jwtService.generateSuperAdminToken(properties.getUsername(), ttlMs);
        log.info("Super-admin session opened for username={}", properties.getUsername());
        return ResponseEntity.ok(ApiResponse.success(SuperAdminLoginResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresIn(properties.getSessionTtlSeconds())
                .build()));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<StatsResponse>> stats() {
        StatsResponse res = StatsResponse.builder()
                .tenantsTotal(tenantRepository.count())
                .tenantsActive(tenantRepository.countByIsActiveTrue())
                .usersTotal(userRepository.countByIsDeletedFalse())
                .apiKeysTotal(apiKeyRepository.count())
                .refreshTokensActive(refreshTokenRepository.countActive(LocalDateTime.now()))
                .auditLogsLast24h(auditLogRepository.countSince(LocalDateTime.now().minusDays(1)))
                .build();
        return ResponseEntity.ok(ApiResponse.success(res));
    }

    @GetMapping("/tenants")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<TenantResponse>>> tenants() {
        List<TenantResponse> list = tenantRepository.findAll().stream()
                .map(TenantResponse::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @GetMapping("/tenants/{tenantKey}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<TenantResponse>> tenant(@PathVariable String tenantKey) {
        Tenant t = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> TenantNotFoundException.byKey(tenantKey));
        return ResponseEntity.ok(ApiResponse.success(TenantResponse.from(t)));
    }

    @GetMapping("/tenants/{tenantKey}/users")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<TenantUserResponse>>> tenantUsers(@PathVariable String tenantKey) {
        Tenant t = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> TenantNotFoundException.byKey(tenantKey));
        List<UserTenant> rows = userTenantRepository.findAllByTenantId(t.getId());
        return ResponseEntity.ok(ApiResponse.success(rows.stream().map(TenantUserResponse::from).toList()));
    }

    @GetMapping("/tenants/{tenantKey}/api-keys")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ApiKeyResponse>>> tenantApiKeys(@PathVariable String tenantKey) {
        Tenant t = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> TenantNotFoundException.byKey(tenantKey));
        List<ApiKey> keys = apiKeyRepository.findAllByTenant(t);
        return ResponseEntity.ok(ApiResponse.success(keys.stream().map(ApiKeyResponse::of).toList()));
    }

    @GetMapping("/audit")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> audit(
            @RequestParam(defaultValue = "50") int limit,
            @RequestParam(defaultValue = "0") int page) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        Page<AuditLog> p = auditLogRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, safeLimit));
        return ResponseEntity.ok(ApiResponse.success(
                p.getContent().stream().map(AuditLogResponse::from).toList()));
    }

    /**
     * Static description of the AuthMax HTTP surface. Useful for the dashboard
     * "Routes" tab so the operator can see what the service exposes without diving
     * into the source.
     */
    @GetMapping("/routes")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, String>>>> routes() {
        List<Map<String, String>> routes = List.of(
                route("POST", "/api/v1/auth/register", "Регистрация пользователя"),
                route("POST", "/api/v1/auth/login", "Логин"),
                route("POST", "/api/v1/auth/login/2fa", "Второй шаг 2FA"),
                route("POST", "/api/v1/auth/refresh", "Обновление access-токена"),
                route("POST", "/api/v1/auth/logout", "Logout текущего устройства"),
                route("POST", "/api/v1/auth/verify-email", "Подтверждение email"),
                route("POST", "/api/v1/auth/resend-verification", "Повторная отправка письма"),
                route("POST", "/api/v1/auth/forgot-password", "Запрос сброса пароля"),
                route("POST", "/api/v1/auth/reset-password", "Сброс пароля по токену"),
                route("GET",  "/api/v1/user/profile", "Профиль текущего пользователя"),
                route("PUT",  "/api/v1/user/profile", "Обновить имя/фамилию"),
                route("PUT",  "/api/v1/user/password", "Сменить пароль"),
                route("PUT",  "/api/v1/user/email", "Сменить email"),
                route("POST", "/api/v1/user/logout-all", "Logout со всех устройств (мгновенно)"),
                route("POST", "/api/v1/validate", "Валидация JWT (X-API-Key)"),
                route("POST", "/api/v1/admin/tenant", "Bootstrap-создание тенанта (X-Admin-Key)"),
                route("GET",  "/api/v1/admin/tenant/{key}", "Просмотр тенанта (TENANT_ADMIN)"),
                route("PUT",  "/api/v1/admin/tenant/{key}", "Обновление тенанта"),
                route("POST", "/api/v1/admin/tenant/{key}/api-keys", "Выдача API-ключа"),
                route("GET",  "/api/v1/admin/tenant/{key}/api-keys", "Листинг API-ключей"),
                route("DELETE","/api/v1/admin/tenant/{key}/api-keys/{id}", "Отзыв API-ключа"),
                route("POST", "/api/v1/admin/super/login", "Логин super-admin"),
                route("GET",  "/api/v1/admin/super/stats", "Сводная статистика"),
                route("GET",  "/api/v1/admin/super/tenants", "Все тенанты"),
                route("GET",  "/api/v1/admin/super/tenants/{key}/users", "Все пользователи тенанта"),
                route("GET",  "/api/v1/admin/super/tenants/{key}/api-keys", "Все API-ключи тенанта"),
                route("GET",  "/api/v1/admin/super/audit", "Последние audit-события"),
                route("GET",  "/api/v1/admin/super/routes", "Этот список")
        );
        return ResponseEntity.ok(ApiResponse.success(routes));
    }

    private static Map<String, String> route(String method, String path, String description) {
        return Map.of("method", method, "path", path, "description", description);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int diff = 0;
        for (int i = 0; i < a.length(); i++) diff |= a.charAt(i) ^ b.charAt(i);
        return diff == 0;
    }
}
