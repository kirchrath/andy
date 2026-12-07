package de.kirchrath.andy.platform.tenancy;

import java.security.Principal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.api.TenantRole;

/**
 * Server edition: the memberships are a claim of the token, {@code [{id, role}]}; an entry with an unknown role is no
 * membership.
 */
public class JwtTenantMemberships implements TenantMemberships {

    private static final String ID = "id";
    private static final String ROLE = "role";

    private final String claim;

    public JwtTenantMemberships(String claim) {
        this.claim = claim;
    }

    @Override
    public Optional<TenantRole> roleIn(Principal principal, UUID tenantId) {
        if (!(principal instanceof JwtAuthenticationToken token)
                || !(token.getToken().getClaims().get(claim) instanceof Collection<?> memberships)) {
            return Optional.empty();
        }
        return memberships.stream()
                .filter(Map.class::isInstance)
                .map(Map.class::cast)
                .filter(membership -> tenantId.toString().equals(String.valueOf(membership.get(ID))))
                .map(membership -> role(membership.get(ROLE)))
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<TenantRole> role(Object value) {
        for (var role : TenantRole.values()) {
            if (role.name().equals(value)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
