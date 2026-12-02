package de.kirchrath.andy.ask.data.query;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.ElementSort;
import de.kirchrath.andy.ask.data.entity.LifeArea;

/**
 * A search in one life area. {@code now} decides which appointments are over. {@code from} (inclusive) and {@code until}
 * (exclusive) limit by the date of the element; {@code words} must all occur in the title, text or a tag.
 */
public record ElementCriteria(
        LifeArea area,
        List<ElementKind> kinds,
        List<String> words,
        String tag,
        UUID projectId,
        boolean currentOnly,
        OffsetDateTime now,
        OffsetDateTime from,
        OffsetDateTime until,
        ElementSort sort,
        int limit) {
}
