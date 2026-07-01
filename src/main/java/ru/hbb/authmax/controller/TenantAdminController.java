package ru.hbb.authmax.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import ru.hbb.authmax.config.AdminProperties;
import ru.hbb.authmax.dto.request.admin.AddCookieOriginRequest;
import ru.hbb.authmax.dto.request.admin.AddEmailDomainRequest;
import ru.hbb.authmax.dto.request.admin.CreateApiKeyRequest;
import ru.hbb.authmax.dto.request.admin.CreateInvitationRequest;
import ru.hbb.authmax.dto.request.admin.CreateOAuthProviderRequest;
import ru.hbb.authmax.dto.request.admin.CreateTenantRequest;
import ru.hbb.authmax.dto.request.admin.UpdateTenantRequest;
import ru.hbb.authmax.dto.response.admin.ApiKeyResponse;
import ru.hbb.authmax.dto.response.admin.CookieOriginResponse;
import ru.hbb.authmax.dto.response.admin.EmailDomainResponse;
import ru.hbb.authmax.dto.response.admin.InvitationResponse;
import ru.hbb.authmax.dto.response.admin.OAuthProviderResponse;
import ru.hbb.authmax.dto.response.admin.TenantResponse;
import ru.hbb.authmax.dto.response.common.ApiResponse;
import ru.hbb.authmax.entity.ApiKey;
import ru.hbb.authmax.entity.OAuthProvider;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.TenantInvitation;
import ru.hbb.authmax.exception.AuthenticationException;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.service.apikey.ApiKeyService;
import ru.hbb.authmax.service.oauth.OAuthProviderService;
import ru.hbb.authmax.service.tenant.InvitationService;
import ru.hbb.authmax.service.tenant.TenantService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/tenant")
@RequiredArgsConstructor
@Slf4j
public class TenantAdminController {

    private final TenantService tenantService;
    private final ApiKeyService apiKeyService;
    private final OAuthProviderService oAuthProviderService;
    private final InvitationService invitationService;
    private final AdminProperties adminProperties;

    /**
     * Bootstrap-create a tenant. Public (no JWT), but the caller must present
     * {@code X-Admin-Key} matching the configured master key.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<TenantResponse>> create(
            HttpServletRequest httpRequest,
            @Valid @RequestBody CreateTenantRequest request) {
        requireAdminKey(httpRequest);
        Tenant t = tenantService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(TenantResponse.from(t)));
    }

    @GetMapping("/{tenantKey}")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<TenantResponse>> get(@PathVariable String tenantKey) {
        assertSameTenant(tenantKey);
        Tenant t = tenantService.get(tenantKey);
        return ResponseEntity.ok(ApiResponse.success(TenantResponse.from(t)));
    }

    @PutMapping("/{tenantKey}")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<TenantResponse>> update(
            @PathVariable String tenantKey,
            @Valid @RequestBody UpdateTenantRequest request) {
        assertSameTenant(tenantKey);
        Tenant t = tenantService.update(tenantKey, request);
        return ResponseEntity.ok(ApiResponse.success(TenantResponse.from(t)));
    }

    @PostMapping("/{tenantKey}/api-keys")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ApiKeyResponse>> createKey(
            @PathVariable String tenantKey,
            @Valid @RequestBody CreateApiKeyRequest request) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        var issued = apiKeyService.issue(tenant, null,
                request.getName(), request.getDescription(),
                request.getScopes(), request.getExpiresAt());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(ApiKeyResponse.ofIssued(issued.entity(), issued.plaintext())));
    }

    @GetMapping("/{tenantKey}/api-keys")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<ApiKeyResponse>>> listKeys(@PathVariable String tenantKey) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        List<ApiKey> keys = apiKeyService.listForTenant(tenant);
        return ResponseEntity.ok(ApiResponse.success(keys.stream().map(ApiKeyResponse::of).toList()));
    }

    @DeleteMapping("/{tenantKey}/api-keys/{keyId}")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> revokeKey(
            @PathVariable String tenantKey,
            @PathVariable Long keyId) {
        assertSameTenant(tenantKey);
        apiKeyService.revoke(keyId);
        return ResponseEntity.ok(ApiResponse.success("API key revoked"));
    }

    @PostMapping("/{tenantKey}/oauth/providers")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<OAuthProviderResponse>> upsertOauthProvider(
            @PathVariable String tenantKey,
            @Valid @RequestBody CreateOAuthProviderRequest request) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        OAuthProvider saved = oAuthProviderService.upsert(tenant, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(OAuthProviderResponse.from(saved)));
    }

    @GetMapping("/{tenantKey}/oauth/providers")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<OAuthProviderResponse>>> listOauthProviders(
            @PathVariable String tenantKey) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        return ResponseEntity.ok(ApiResponse.success(
                oAuthProviderService.list(tenant).stream().map(OAuthProviderResponse::from).toList()));
    }

    @DeleteMapping("/{tenantKey}/oauth/providers/{providerId}")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteOauthProvider(
            @PathVariable String tenantKey,
            @PathVariable Long providerId) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        oAuthProviderService.delete(tenant, providerId);
        return ResponseEntity.ok(ApiResponse.success("OAuth provider removed"));
    }

    // ===== Email-domain allow-list (corporate registration / auto-join) =====

    @PostMapping("/{tenantKey}/email-domains")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<EmailDomainResponse>> addEmailDomain(
            @PathVariable String tenantKey,
            @Valid @RequestBody AddEmailDomainRequest request) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        var saved = tenantService.addEmailDomain(tenant, request.getDomain());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(EmailDomainResponse.from(saved)));
    }

    @GetMapping("/{tenantKey}/email-domains")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<EmailDomainResponse>>> listEmailDomains(
            @PathVariable String tenantKey) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        return ResponseEntity.ok(ApiResponse.success(
                tenantService.listEmailDomains(tenant).stream().map(EmailDomainResponse::from).toList()));
    }

    @DeleteMapping("/{tenantKey}/email-domains/{id}")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> removeEmailDomain(
            @PathVariable String tenantKey,
            @PathVariable Long id) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        tenantService.removeEmailDomain(tenant, id);
        return ResponseEntity.ok(ApiResponse.success("Domain removed"));
    }

    // ===== Cookie-origin allow-list (cookie auth / CSRF) =====

    @PostMapping("/{tenantKey}/cookie-origins")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CookieOriginResponse>> addCookieOrigin(
            @PathVariable String tenantKey,
            @Valid @RequestBody AddCookieOriginRequest request) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        var saved = tenantService.addCookieOrigin(tenant, request.getOrigin());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(CookieOriginResponse.from(saved)));
    }

    @GetMapping("/{tenantKey}/cookie-origins")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<CookieOriginResponse>>> listCookieOrigins(
            @PathVariable String tenantKey) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        return ResponseEntity.ok(ApiResponse.success(
                tenantService.listCookieOrigins(tenant).stream().map(CookieOriginResponse::from).toList()));
    }

    @DeleteMapping("/{tenantKey}/cookie-origins/{id}")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> removeCookieOrigin(
            @PathVariable String tenantKey,
            @PathVariable Long id) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        tenantService.removeCookieOrigin(tenant, id);
        return ResponseEntity.ok(ApiResponse.success("Origin removed"));
    }

    // ===== Invitations (INVITE_ONLY registration) =====

    @PostMapping("/{tenantKey}/invitations")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<InvitationResponse>> createInvitation(
            @PathVariable String tenantKey,
            @Valid @RequestBody CreateInvitationRequest request) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        TenantInvitation invitation = invitationService.create(
                tenant, request.getEmail(), request.getRole(), currentSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(InvitationResponse.ofIssued(invitation)));
    }

    @GetMapping("/{tenantKey}/invitations")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<InvitationResponse>>> listInvitations(
            @PathVariable String tenantKey) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.list(tenant).stream().map(InvitationResponse::from).toList()));
    }

    @DeleteMapping("/{tenantKey}/invitations/{id}")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> revokeInvitation(
            @PathVariable String tenantKey,
            @PathVariable Long id) {
        assertSameTenant(tenantKey);
        Tenant tenant = tenantService.get(tenantKey);
        invitationService.revoke(tenant, id);
        return ResponseEntity.ok(ApiResponse.success("Invitation revoked"));
    }

    private String currentSubject() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthmaxPrincipal p) {
            return p.getEmail() != null ? p.getEmail() : p.getSubject();
        }
        return null;
    }

    private void requireAdminKey(HttpServletRequest request) {
        String header = request.getHeader(adminProperties.getHeaderName());
        String expected = adminProperties.getRegistrationKey();
        if (expected == null || expected.isBlank()
                || header == null || !expected.equals(header)) {
            throw new AuthenticationException("Invalid admin key");
        }
    }

    private void assertSameTenant(String tenantKey) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            throw new AuthenticationException("Authentication required");
        }
        AuthmaxPrincipal principal = (AuthmaxPrincipal) auth.getPrincipal();
        // ADMIN super-role can cross tenants; tenant admins are pinned to their own tenant.
        if (!"ADMIN".equals(principal.getRole())
                && (principal.getTenantKey() == null || !principal.getTenantKey().equals(tenantKey))) {
            throw new AuthenticationException("Access to another tenant is denied");
        }
    }
}
