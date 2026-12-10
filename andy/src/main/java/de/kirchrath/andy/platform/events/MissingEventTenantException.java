package de.kirchrath.andy.platform.events;

/** An event for a handler of tenant data came without a tenant: it cannot be handled. */
public class MissingEventTenantException extends IllegalStateException {

    public MissingEventTenantException(String handler) {
        super("The event for " + handler + " has no tenant");
    }
}
