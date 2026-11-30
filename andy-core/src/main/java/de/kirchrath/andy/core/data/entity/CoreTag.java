package de.kirchrath.andy.core.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.With;

/** A tag that was assigned to an element of the life area; the AI is offered these tags again to reuse them. */
public record CoreTag(
        @With @Id UUID id,
        LifeArea area,
        String name,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<CoreTag> {
}
