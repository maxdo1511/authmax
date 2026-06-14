package ru.hbb.authmax.service.oauth;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Looks up the right {@link OAuthProviderAdapter} by provider name (case-insensitive).
 */
@Component
public class OAuthAdapterRegistry {

    private final Map<String, OAuthProviderAdapter> byName;

    public OAuthAdapterRegistry(List<OAuthProviderAdapter> adapters) {
        this.byName = adapters.stream()
                .collect(Collectors.toMap(a -> a.providerName().toUpperCase(),
                        Function.identity(), (a, b) -> a));
    }

    public OAuthProviderAdapter require(String providerName) {
        OAuthProviderAdapter a = byName.get(providerName.toUpperCase());
        if (a == null) {
            throw new IllegalArgumentException("Unknown OAuth provider: " + providerName);
        }
        return a;
    }
}
