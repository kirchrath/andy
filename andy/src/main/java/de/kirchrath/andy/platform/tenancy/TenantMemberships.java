package de.kirchrath.andy.platform.tenancy;

import java.security.Principal;
import java.util.Optional;
import java.util.UUID;

import de.kirchrath.andy.platform.api.TenantRole;

/** The role of the signed-in user in a tenant; empty if the user is no member. */
public interface TenantMemberships {

    Optional<TenantRole> roleIn(Principal principal, UUID tenantId);
}
