package de.kirchrath.andy.platform.api;

import java.security.Principal;
import java.util.Optional;
import java.util.UUID;

/** The role of the signed-in user in a tenant; empty if the user is no member. */
public interface TenantMemberships {

    Optional<TenantRole> roleIn(Principal principal, UUID tenantId);
}
