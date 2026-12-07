package de.kirchrath.andy.platform.api;

import java.util.UUID;

/** Tells whether a tenant exists and is not locked; given by the tenant register. */
public interface ActiveTenants {

    boolean isActive(UUID tenantId);
}
