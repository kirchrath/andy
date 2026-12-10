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
 * How far a mailbox was read: its UIDVALIDITY and the UID up to which the emails were handed to the analysis (both missing
 * until the first successful read) or, for a calendar, the sync token of the server, how many reads failed one after the other and the time before which the source is not read again (backoff) and when a CalDAV calendar was last read as a whole; {@code skippedMails} counts the mails left out by the exclusions.
 */
@Builder(toBuilder = true)
public record SourceCursor(
        @With @Id UUID id,
        UUID sourceId,
        Long uidValidity,
        Long lastUid,
        String syncToken,
        int failures,
        OffsetDateTime nextAttempt,
        OffsetDateTime fullReadAt,
        long skippedMails,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<SourceCursor> {
}
