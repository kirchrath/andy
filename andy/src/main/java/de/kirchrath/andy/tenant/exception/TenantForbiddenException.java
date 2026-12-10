package de.kirchrath.andy.tenant.exception;

/** Only an owner of the tenant may do this. */
public class TenantForbiddenException extends RuntimeException {

    public TenantForbiddenException(String message) {
        super(message);
    }
}
