package ru.hbb.authmax.service.oauth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.dto.request.admin.CreateOAuthProviderRequest;
import ru.hbb.authmax.entity.OAuthProvider;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.repository.OAuthProviderRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuthProviderService {

    private final OAuthProviderRepository repository;
    private final OAuthAdapterRegistry adapters;

    @Transactional
    public OAuthProvider upsert(Tenant tenant, CreateOAuthProviderRequest req) {
        String name = req.getProviderName().toUpperCase();
        // Verify the adapter exists — otherwise the row would be unusable at runtime.
        adapters.require(name);

        OAuthProvider existing = repository.findByTenantAndProviderName(tenant, name).orElse(null);
        if (existing == null) {
            OAuthProvider p = OAuthProvider.builder()
                    .tenant(tenant)
                    .providerName(name)
                    .clientId(req.getClientId())
                    .clientSecret(req.getClientSecret())
                    .authorizationUri(req.getAuthorizationUri())
                    .tokenUri(req.getTokenUri())
                    .userInfoUri(req.getUserInfoUri())
                    .scopes(req.getScopes())
                    .isActive(req.getIsActive() == null || req.getIsActive())
                    .build();
            return repository.save(p);
        }
        existing.setClientId(req.getClientId());
        existing.setClientSecret(req.getClientSecret());
        if (req.getAuthorizationUri() != null) existing.setAuthorizationUri(req.getAuthorizationUri());
        if (req.getTokenUri() != null) existing.setTokenUri(req.getTokenUri());
        if (req.getUserInfoUri() != null) existing.setUserInfoUri(req.getUserInfoUri());
        if (req.getScopes() != null) existing.setScopes(req.getScopes());
        if (req.getIsActive() != null) existing.setIsActive(req.getIsActive());
        return repository.save(existing);
    }

    public List<OAuthProvider> list(Tenant tenant) {
        return repository.findAllByTenant(tenant);
    }

    @Transactional
    public void delete(Tenant tenant, Long providerId) {
        OAuthProvider p = repository.findById(providerId)
                .orElseThrow(() -> new AuthmaxException("OAuth provider not found",
                        "OAUTH_PROVIDER_NOT_FOUND", HttpStatus.NOT_FOUND));
        if (!p.getTenant().getId().equals(tenant.getId())) {
            throw new AuthmaxException("Provider belongs to another tenant",
                    "TENANT_MISMATCH", HttpStatus.FORBIDDEN);
        }
        repository.delete(p);
    }
}
