package de.kirchrath.andy.tenant.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/** A tenant in the register (global schema); its data lives in its own schema {@code schemaName}. */
@Builder(toBuilder = true)
public record Tenant(
        @With @Id UUID id,
        String name,
        @With TenantState status,
        String schemaName,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<Tenant> {
}
