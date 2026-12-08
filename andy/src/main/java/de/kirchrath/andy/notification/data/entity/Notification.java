package de.kirchrath.andy.notification.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import de.kirchrath.andy.platform.api.NotificationKind;
import lombok.Builder;
import lombok.With;

/**
 * An open notification for one member ({@code recipient}, the {@code sub}) about a subject, e.g. a source to connect again.
 * It is deleted once the cause is fixed.
 */
@Builder(toBuilder = true)
public record Notification(
        @With @Id UUID id,
        String recipient,
        NotificationKind kind,
        UUID subjectId,
        String text,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Notification> {
}
