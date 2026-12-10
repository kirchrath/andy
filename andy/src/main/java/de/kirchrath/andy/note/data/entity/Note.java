package de.kirchrath.andy.note.data.entity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/**
 * A note of the tenant. {@code source} and {@code sourceId} tell where it came from, {@code originFrom} and
 * {@code originSubject} give sender and subject of an email; {@code edited} protects it from being overwritten by a newer
 * version of its source.
 */
@Builder(toBuilder = true)
public record Note(
        @With @Id UUID id,
        NoteSource source,
        UUID sourceId,
        UUID originSourceId,
        String originFrom,
        String originSubject,
        String triggeredBy,
        String title,
        String summary,
        NoteStatus status,
        OffsetDateTime archivedDate,
        boolean edited,
        UUID projectId,
        @Transient List<String> tags,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Note> {
}
