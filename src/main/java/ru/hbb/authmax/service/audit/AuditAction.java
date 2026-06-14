package ru.hbb.authmax.service.audit;

public final class AuditAction {
    public static final String LOGIN = "LOGIN";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String LOGOUT = "LOGOUT";
    public static final String REGISTER = "REGISTER";
    public static final String EMAIL_VERIFIED = "EMAIL_VERIFIED";
    public static final String PASSWORD_RESET_REQUESTED = "PASSWORD_RESET_REQUESTED";
    public static final String PASSWORD_RESET = "PASSWORD_RESET";
    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";
    public static final String EMAIL_CHANGED = "EMAIL_CHANGED";
    public static final String TWO_FA_CHALLENGE_ISSUED = "2FA_CHALLENGE_ISSUED";
    public static final String TWO_FA_VERIFIED = "2FA_VERIFIED";
    public static final String API_KEY_ISSUED = "API_KEY_ISSUED";
    public static final String API_KEY_REVOKED = "API_KEY_REVOKED";
    public static final String TENANT_CREATED = "TENANT_CREATED";
    public static final String TENANT_UPDATED = "TENANT_UPDATED";

    private AuditAction() {
    }
}
