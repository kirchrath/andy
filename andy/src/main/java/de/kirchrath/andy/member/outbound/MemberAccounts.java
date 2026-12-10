package de.kirchrath.andy.member.outbound;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.member.exception.MemberConflictException;
import de.kirchrath.andy.platform.api.ServerEdition;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The accounts of the members in Keycloak: the user attribute {@code andy_tenants} holds {@code [{id, role}]} as JSON, a
 * mapper of the realm puts it into the token. andy-admin keeps the same attribute (first owner, deleted tenants).
 */
@Slf4j
@ServerEdition
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class MemberAccounts {

    static final String ATTRIBUTE = "andy_tenants";
    static final String MEMBER = "MEMBER";
    static final String UPDATE_PASSWORD = "UPDATE_PASSWORD";
    private static final TypeReference<List<Membership>> MEMBERSHIPS = new TypeReference<>() {
    };

    private final RealmResource realm;
    private final JsonMapper jsonMapper;

    public MemberAccounts(RealmResource realm, JsonMapper jsonMapper) {
        this.realm = realm;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Makes the person with the e-mail a member of the tenant and returns the id of the account. A missing account is
     * created, and Keycloak sends the e-mail to set a password; an existing account gets no e-mail.
     *
     * @throws MemberConflictException if the account is a member of the tenant already
     */
    public UUID addMember(UUID tenantId, String email) {
        var accountId = findOrCreate(email);
        var user = realm.users().get(accountId);
        var representation = user.toRepresentation();
        var memberships = new ArrayList<>(membershipsOf(representation));
        if (memberships.stream().anyMatch(membership -> membership.id().equals(tenantId))) {
            throw new MemberConflictException("The account " + accountId + " is a member of the tenant already");
        }
        memberships.add(new Membership(tenantId, MEMBER));
        representation.singleAttribute(ATTRIBUTE, jsonMapper.writeValueAsString(memberships));
        user.update(representation);
        if (representation.getRequiredActions().contains(UPDATE_PASSWORD)) {
            user.executeActionsEmail(List.of(UPDATE_PASSWORD));
        }
        log.info("Account {} is member of tenant {}", accountId, tenantId);
        return UUID.fromString(accountId);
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

    /** One entry of {@code andy_tenants}; the role is {@code OWNER} or {@code MEMBER}. */
    record Membership(UUID id, String role) {
    }
}
