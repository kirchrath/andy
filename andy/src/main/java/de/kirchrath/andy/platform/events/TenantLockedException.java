package de.kirchrath.andy.platform.events;

import java.util.UUID;

/** An event of a locked tenant: it is retried and then kept as dead letter, so it can be handled again after unlocking. */
public class TenantLockedException extends IllegalStateException {

    public TenantLockedException(UUID tenantId) {
        super("Tenant " + tenantId + " is locked");
    }
}
