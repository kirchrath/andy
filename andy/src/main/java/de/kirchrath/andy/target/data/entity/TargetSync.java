package de.kirchrath.andy.target.data.entity;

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
 * The state of an element ({@code elementId}, at {@code elementVersion}) in a target. {@code content} is the iCalendar text to
 * send, {@code transferred} tells whether the target has the element already (then it is updated, and gone if it was
 * deleted there), {@code externalId} the id the target gave it (Google Tasks), {@code attempts} the failed tries since the last change, {@code nextAttempt} when to try next.
 */
@Builder(toBuilder = true)
public record TargetSync(
        @With @Id UUID id,
        UUID targetId,
        UUID elementId,
        long elementVersion,
        TargetSyncStatus status,
        String content,
        boolean transferred,
        OffsetDateTime transferredDate,
        int attempts,
        OffsetDateTime nextAttempt,
        String failure,
        String externalId,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<TargetSync> {
}
