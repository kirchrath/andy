package de.kirchrath.andy.source.data.entity;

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
 * An element a source made from an entry ({@code href}) of its calendar; {@code id} is the id of the element. {@code revision}
 * counts how often the entry changed in the source; {@code contentHash} tells whether the element changed since the last read; {@code deleted} tells that the entry (or the instance of a series) is gone.
 */
@Builder(toBuilder = true)
public record SourceElement(
        @With @Id UUID id,
        UUID sourceId,
        String href,
        SourceElementKind kind,
        long revision,
        boolean deleted,
        String contentHash,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<SourceElement> {
}
