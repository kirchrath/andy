package de.kirchrath.andy.ask.dto;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What a search of the items looks for; every part that is {@code null} (or empty) does not restrict.
 *
 * @param kinds   the kinds of the items
 * @param text    words that all have to occur in the title, the text or the tags (case ignored)
 * @param active  {@code true} only current items (open task, active note, scheduled appointment, ...), {@code false} only the others
 * @param from    the earliest point in time of the item (inclusive)
 * @param until   the end of the period (exclusive)
 * @param tag     a tag of the item (case ignored)
 * @param project the project of the item
 */
public record AskSearchDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Set<AskKindDto> kinds,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String text,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean active,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime from,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime until,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String tag,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID project) {
}
