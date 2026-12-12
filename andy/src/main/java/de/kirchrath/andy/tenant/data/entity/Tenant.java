package de.kirchrath.andy.tenant.data.entity;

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
 * A tenant in the register (global schema); its data lives in its own schema {@code schemaName}. {@code maxFileSizeBytes},
 * {@code ollamaAllowed} and {@code adminVersion} (the version of the last applied event of andy-admin) are only set by andy-admin;
 * {@code dataKey} is the data key of the tenant, wrapped with the master key (see {@code TenantEncryption}).
 */
@Builder(toBuilder = true)
public record Tenant(
        @With @Id UUID id,
        String name,
        @With TenantState status,
        String schemaName,
        Long maxFileSizeBytes,
        boolean ollamaAllowed,
        Long adminVersion,
        String dataKey,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Tenant> {
}
