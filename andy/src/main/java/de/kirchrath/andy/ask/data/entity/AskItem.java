package de.kirchrath.andy.ask.data.entity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.Id;

/**
 * An element or project as the questions read it. {@code version} is the version of the event of the element, not an optimistic
 * lock: only newer events change the item. {@code startsAt} and {@code endsAt} are the point in time the element belongs to.
 */
public record AskItem(
        @Id UUID id,
        AskKind kind,
        String title,
        String body,
        String status,
        boolean active,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        UUID projectId,
        List<String> tags,
        long version,
        OffsetDateTime changedDate) {
}
