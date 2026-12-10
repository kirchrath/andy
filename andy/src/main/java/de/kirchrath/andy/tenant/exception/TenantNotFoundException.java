package de.kirchrath.andy.tenant.exception;

/** The tenant is not in the register. */
public class TenantNotFoundException extends RuntimeException {

    public TenantNotFoundException(String message) {
        super(message);
    }
}
