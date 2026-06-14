package ru.hbb.authmax.service.oauth;

/**
 * Normalized user info returned by an OAuth provider after the token exchange.
 * Adapters translate provider-specific JSON into this shape.
 */
public record OAuthUserInfo(
        String providerUserId,
        String email,
        String firstName,
        String lastName
) {
}
