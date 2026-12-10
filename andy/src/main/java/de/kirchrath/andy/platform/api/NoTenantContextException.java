package de.kirchrath.andy.platform.api;

/** Thrown when the database is used without a tenant (or the global context): without a tenant there is no data. */
public class NoTenantContextException extends IllegalStateException {

    public NoTenantContextException() {
        super("No tenant context: the database is only used for a tenant or, by the tenant register, globally");
    }
}
