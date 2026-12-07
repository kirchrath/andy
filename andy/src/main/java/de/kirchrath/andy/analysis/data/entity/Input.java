package de.kirchrath.andy.analysis.data.entity;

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
 * An input of a member that Andy analyzes. {@code attempts} counts the failed analyses, {@code queuedAt} tells when a worker
 * got the job (the lease), {@code nextAttemptAt} when the analysis may start (again), {@code failure} why the last one failed.
 */
@Builder(toBuilder = true)
public record Input(
        @With @Id UUID id,
        String text,
        InputStatus status,
        int attempts,
        OffsetDateTime queuedAt,
        OffsetDateTime nextAttemptAt,
        String failure,
        UUID projectId,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Input> {
}
