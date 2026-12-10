package de.kirchrath.andy.admin.outbound;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The memberships of the tenants in Keycloak: the user attribute {@code andy_tenants} holds {@code [{id, role}]} as JSON,
 * a mapper of the realm puts it into the token.
 */
@Slf4j
@Component
public class TenantMemberships {

    static final String ATTRIBUTE = "andy_tenants";
    static final String OWNER = "OWNER";
    static final String UPDATE_PASSWORD = "UPDATE_PASSWORD";
    static final int PAGE_SIZE = 100;
    private static final TypeReference<List<Membership>> MEMBERSHIPS = new TypeReference<>() {
    };

    private final RealmResource realm;
    private final JsonMapper jsonMapper;

    public TenantMemberships(RealmResource realm, JsonMapper jsonMapper) {
        this.realm = realm;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Makes the user with the e-mail owner of the tenant; a missing account is created. As long as the account has no
     * password yet, Keycloak sends the e-mail to set one (again, if the operator retries).
     */
    public void addOwner(UUID tenantId, String email) {
        var user = realm.users().get(findOrCreate(email));
        var representation = user.toRepresentation();
        var memberships = new ArrayList<>(membershipsOf(representation).stream()
                .filter(membership -> !membership.id().equals(tenantId))
                .toList());
        memberships.add(new Membership(tenantId, OWNER));
        representation.singleAttribute(ATTRIBUTE, jsonMapper.writeValueAsString(memberships));
        user.update(representation);
        if (representation.getRequiredActions().contains(UPDATE_PASSWORD)) {
            user.executeActionsEmail(List.of(UPDATE_PASSWORD));
        }
        log.info("Account {} is owner of tenant {}", representation.getId(), tenantId);
    }

    /** Removes the tenant from the memberships of all accounts; the accounts stay. */
    public void removeTenant(UUID tenantId) {
        var first = 0;
        List<UserRepresentation> page;
        do {
            page = realm.users().search(null, first, PAGE_SIZE, false);
            page.forEach(representation -> removeFrom(representation, tenantId));
            first += PAGE_SIZE;
        } while (page.size() == PAGE_SIZE);
    }

    private void removeFrom(UserRepresentation representation, UUID tenantId) {
        var memberships = membershipsOf(representation);
        var remaining = memberships.stream().filter(membership -> !membership.id().equals(tenantId)).toList();
        if (remaining.size() == memberships.size()) {
            return;
        }
        representation.singleAttribute(ATTRIBUTE, jsonMapper.writeValueAsString(remaining));
        user(representation).update(representation);
        log.info("Account {} is no member of tenant {} anymore", representation.getId(), tenantId);
    }

    private String findOrCreate(String email) {
        var found = realm.users().searchByEmail(email, true);
        if (!found.isEmpty()) {
            return found.getFirst().getId();
        }
        var representation = new UserRepresentation();
        representation.setUsername(email);
        representation.setEmail(email);
        representation.setEnabled(true);
        representation.setRequiredActions(List.of(UPDATE_PASSWORD));
        try (var response = realm.users().create(representation)) {
            return CreatedResponseUtil.getCreatedId(response);
        }
    }

    private List<Membership> membershipsOf(UserRepresentation representation) {
        var value = representation.firstAttribute(ATTRIBUTE);
        return value == null ? List.of() : jsonMapper.readValue(value, MEMBERSHIPS);
    }

    private UserResource user(UserRepresentation representation) {
        return realm.users().get(representation.getId());
    }

    /** One entry of {@code andy_tenants}; the role is {@code OWNER} or {@code MEMBER}. */
    record Membership(UUID id, String role) {
    }
}
