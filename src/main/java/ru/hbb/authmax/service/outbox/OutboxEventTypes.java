package ru.hbb.authmax.service.outbox;

/**
 * Canonical event type strings used by the outbox. Strings are public API written to the DB,
 * so renaming requires a migration.
 */
public final class OutboxEventTypes {

    public static final String EMAIL_VERIFICATION_REQUESTED = "EMAIL_VERIFICATION_REQUESTED";
    public static final String PASSWORD_RESET_REQUESTED = "PASSWORD_RESET_REQUESTED";
    public static final String TWO_FACTOR_CODE_REQUESTED = "TWO_FACTOR_CODE_REQUESTED";
    public static final String INVITATION_CREATED = "INVITATION_CREATED";

    private OutboxEventTypes() {
    }
}
