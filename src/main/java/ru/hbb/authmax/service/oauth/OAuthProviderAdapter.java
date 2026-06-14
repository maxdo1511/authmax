package ru.hbb.authmax.service.oauth;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Per-provider strategy. Knows the well-known endpoint URIs and how to map provider-specific
 * user-info responses into a normalized {@link OAuthUserInfo}.
 * <p>
 * The well-known fields are used as fallbacks when the operator hasn't filled them in the
 * {@code oauth_providers} row.
 */
public interface OAuthProviderAdapter {

    /** Provider key as stored in the database (e.g. "YANDEX", "GOOGLE"). */
    String providerName();

    String defaultAuthorizationUri();
    String defaultTokenUri();
    String defaultUserInfoUri();
    List<String> defaultScopes();

    OAuthUserInfo parseUserInfo(JsonNode response);
}
