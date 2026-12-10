package de.kirchrath.andy.member.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/**
 * A member of the tenant, for the member list; the id is the account in Keycloak ({@code sub}). Whether a user may access
 * the tenant is decided by the token ({@code andy_tenants}), not by this list. Names are known once the member accessed
 * the tenant.
 */
@Builder(toBuilder = true)
public record Member(
        @With @Id UUID id,
        String email,
        String firstName,
        String lastName,
        MemberRole role,
        MemberStatus status,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Member> {
}
