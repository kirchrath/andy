package de.kirchrath.andy.platform.tenancy;

import java.security.Principal;
import java.util.Optional;
import java.util.UUID;

import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.api.TenantRole;

/** Local edition: the one user is owner of every tenant. */
public class LocalTenantMemberships implements TenantMemberships {

    @Override
    public Optional<TenantRole> roleIn(Principal principal, UUID tenantId) {
        return Optional.of(TenantRole.OWNER);
    }
}
