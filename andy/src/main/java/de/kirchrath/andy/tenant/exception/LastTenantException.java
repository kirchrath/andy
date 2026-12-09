package de.kirchrath.andy.tenant.exception;

/** The last remaining tenant of the local edition is not deleted. */
public class LastTenantException extends RuntimeException {

    public LastTenantException(String message) {
        super(message);
    }
}
