package ru.hbb.authmax.entity;

/**
 * How a tenant's clients receive their tokens.
 */
public enum AuthDelivery {
    /**
     * Tokens are returned in the JSON body; clients send the access token back via
     * {@code Authorization: Bearer}. The original behaviour, suitable for mobile apps,
     * backend services and cross-origin SPAs.
     */
    HEADER,

    /**
     * Tokens are delivered as {@code HttpOnly} cookies. The refresh token lives only in a
     * cookie (never the body); the access token is set as a cookie too. Suitable for web
     * apps served from a domain registered in the tenant's cookie-origin allow-list. CSRF
     * protection (Origin validation) applies to state-changing requests in this mode.
     */
    COOKIE
}
