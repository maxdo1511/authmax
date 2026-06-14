package ru.hbb.authmax.service.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Yandex OAuth 2.0 adapter. See https://yandex.ru/dev/id/doc/ru/
 */
@Component
public class YandexProviderAdapter implements OAuthProviderAdapter {

    public static final String NAME = "YANDEX";

    @Override
    public String providerName() {
        return NAME;
    }

    @Override
    public String defaultAuthorizationUri() {
        return "https://oauth.yandex.ru/authorize";
    }

    @Override
    public String defaultTokenUri() {
        return "https://oauth.yandex.ru/token";
    }

    @Override
    public String defaultUserInfoUri() {
        return "https://login.yandex.ru/info?format=json";
    }

    @Override
    public List<String> defaultScopes() {
        return List.of("login:email", "login:info");
    }

    @Override
    public OAuthUserInfo parseUserInfo(JsonNode r) {
        String id = textOrNull(r, "id");
        String email = textOrNull(r, "default_email");
        if (email == null) {
            // Some accounts only expose emails[] without default_email.
            JsonNode emails = r.path("emails");
            if (emails.isArray() && emails.size() > 0) {
                email = emails.get(0).asText(null);
            }
        }
        return new OAuthUserInfo(
                id,
                email,
                textOrNull(r, "first_name"),
                textOrNull(r, "last_name")
        );
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }
}
