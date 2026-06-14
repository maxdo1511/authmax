package ru.hbb.authmax.service.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * GitHub OAuth 2.0 adapter. NOTE: GitHub may not return a public email in /user; the operator
 * should request the {@code user:email} scope and we'd need a second call to /user/emails to
 * fetch verified ones. For now we trust whatever /user returns — accounts with a private email
 * will need manual linking.
 */
@Component
public class GithubProviderAdapter implements OAuthProviderAdapter {

    public static final String NAME = "GITHUB";

    @Override
    public String providerName() {
        return NAME;
    }

    @Override
    public String defaultAuthorizationUri() {
        return "https://github.com/login/oauth/authorize";
    }

    @Override
    public String defaultTokenUri() {
        return "https://github.com/login/oauth/access_token";
    }

    @Override
    public String defaultUserInfoUri() {
        return "https://api.github.com/user";
    }

    @Override
    public List<String> defaultScopes() {
        return List.of("read:user", "user:email");
    }

    @Override
    public OAuthUserInfo parseUserInfo(JsonNode r) {
        String name = textOrNull(r, "name");
        String firstName = null;
        String lastName = null;
        if (name != null) {
            int sp = name.indexOf(' ');
            if (sp > 0) {
                firstName = name.substring(0, sp);
                lastName = name.substring(sp + 1);
            } else {
                firstName = name;
            }
        }
        return new OAuthUserInfo(
                textOrNull(r, "id"),
                textOrNull(r, "email"),
                firstName,
                lastName
        );
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }
}
