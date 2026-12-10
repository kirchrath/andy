package de.kirchrath.andy.platform.api;

import java.util.List;
import java.util.UUID;

/** The ids of all tenants that can be used, for work that is done for every tenant (e.g. a scheduler); given by the tenant register. */
public interface ActiveTenantIds {

    List<UUID> activeIds();
}
