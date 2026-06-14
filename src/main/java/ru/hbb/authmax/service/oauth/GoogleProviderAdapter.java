package ru.hbb.authmax.service.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Google OAuth 2.0 adapter (Sign in with Google / OpenID Connect userinfo).
 */
@Component
public class GoogleProviderAdapter implements OAuthProviderAdapter {

    public static final String NAME = "GOOGLE";

    @Override
    public String providerName() {
        return NAME;
    }

    @Override
    public String defaultAuthorizationUri() {
        return "https://accounts.google.com/o/oauth2/v2/auth";
    }

    @Override
    public String defaultTokenUri() {
        return "https://oauth2.googleapis.com/token";
    }

    @Override
    public String defaultUserInfoUri() {
        return "https://openidconnect.googleapis.com/v1/userinfo";
    }

    @Override
    public List<String> defaultScopes() {
        return List.of("openid", "email", "profile");
    }

    @Override
    public OAuthUserInfo parseUserInfo(JsonNode r) {
        return new OAuthUserInfo(
                textOrNull(r, "sub"),
                textOrNull(r, "email"),
                textOrNull(r, "given_name"),
                textOrNull(r, "family_name")
        );
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }
}
