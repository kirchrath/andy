package de.kirchrath.andy.oauthapp.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

import de.kirchrath.andy.platform.api.EntityWithId;
import de.kirchrath.andy.platform.api.OAuthProvider;
import lombok.Builder;
import lombok.With;

/**
 * The OAuth application a tenant registered at a provider; at most one per provider. {@code clientSecret} is encrypted with
 * the data key of the tenant and missing for an application without a secret.
 */
@Table("oauth_application")
@Builder(toBuilder = true)
public record OAuthApplication(
        @With @Id UUID id,
        OAuthProvider provider,
        String clientId,
        String clientSecret,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<OAuthApplication> {
}
