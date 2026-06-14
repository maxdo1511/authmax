package ru.hbb.authmax.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when a tenant is not found
 */
public class TenantNotFoundException extends AuthmaxException {

    /**
     * Constructor with custom message
     */
    public TenantNotFoundException(String message) {
        super(message, "TENANT_NOT_FOUND", HttpStatus.NOT_FOUND);
    }

    /**
     * Constructor for tenant not found by ID
     */
    public TenantNotFoundException(Long tenantId) {
        super("Tenant not found with ID: " + tenantId, "TENANT_NOT_FOUND", HttpStatus.NOT_FOUND);
    }

    /**
     * Static factory method for tenant not found by key
     */
    public static TenantNotFoundException byKey(String tenantKey) {
        return new TenantNotFoundException("Tenant not found with key: " + tenantKey);
    }
}
