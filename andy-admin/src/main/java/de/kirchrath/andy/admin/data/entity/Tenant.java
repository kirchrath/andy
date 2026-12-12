package de.kirchrath.andy.admin.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

import lombok.Builder;
import lombok.With;

@Builder(toBuilder = true)
@With
@Table("tenant")
public record Tenant(
        @Id UUID id,
        String name,
        long maxFileSizeBytes,
        boolean ollamaAllowed,
        String ownerEmail,
        String note,
        TenantStatus status,
        OffsetDateTime deleteAfter,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Tenant> {
}
