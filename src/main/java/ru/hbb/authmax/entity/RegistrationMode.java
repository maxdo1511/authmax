package ru.hbb.authmax.entity;

/**
 * Who is allowed to create an account in a tenant. Enforced on every account-creation path
 * (password registration and first OAuth login), but never on login of existing members.
 */
public enum RegistrationMode {
    /** Anyone can self-register. */
    OPEN,

    /** Self-registration is allowed only for emails whose domain is in the allow-list. */
    DOMAIN_WHITELIST,

    /** Accounts are created only by accepting an admin-issued invitation. */
    INVITE_ONLY,

    /** No new accounts can be created. */
    DISABLED
}
