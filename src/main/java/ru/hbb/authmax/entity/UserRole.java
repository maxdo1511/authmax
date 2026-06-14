package ru.hbb.authmax.entity;

/**
 * Enum representing user roles within a tenant
 */
public enum UserRole {
    /**
     * Regular user with basic access
     */
    USER,

    /**
     * Administrator with elevated permissions for the tenant
     */
    ADMIN,

    /**
     * Tenant administrator with full control over tenant settings
     */
    TENANT_ADMIN
}
