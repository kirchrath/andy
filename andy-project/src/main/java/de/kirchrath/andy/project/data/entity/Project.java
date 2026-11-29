package de.kirchrath.andy.project.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.Builder;
import lombok.With;

/** {@code nameKey} is the name without case and surrounding blanks; it is unique per area and not rejected project. */
@Builder(toBuilder = true)
public record Project(
        @With @Id UUID id,
        String name,
        String nameKey,
        String description,
        ProjectStatus status,
        LifeArea area,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<Project> {
}
