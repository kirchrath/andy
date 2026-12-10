package de.kirchrath.andy.project.data.entity;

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
 * A project of the tenant, a collector of tasks, appointments and notes. {@code nameKey} is the name without case and
 * surrounding blanks; it is unique among the projects that are not rejected.
 */
@Builder(toBuilder = true)
public record Project(
        @With @Id UUID id,
        String name,
        String nameKey,
        String description,
        ProjectStatus status,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Project> {
}
