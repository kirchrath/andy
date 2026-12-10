package de.kirchrath.andy.source.api;

import java.time.OffsetDateTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A task a calendar source read; sent to the {@code task} module. {@code id}, {@code revision} and {@code deleted} work as for
 * {@link SourceAppointmentEventDto}; {@code completed} is the status in the source.
 */
public record SourceTaskEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long revision,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) SourceTaskPriorityDto priority,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) boolean completed) {
}
