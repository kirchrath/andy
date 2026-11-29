package de.kirchrath.andy.core.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.With;

public record TaskElement(
        @With @Id UUID id,
        UUID outboundEventId,
        String title,
        String description,
        OffsetDateTime dueDate,
        TaskPriority priority,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<TaskElement> {
}
