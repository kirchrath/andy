package de.kirchrath.andy.source.api;

import java.time.OffsetDateTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An appointment a calendar source read; sent to the {@code appointment} module. {@code id} is the id of the appointment (it
 * follows from source, entry and instance, so the same entry always changes the same appointment), {@code revision} counts the
 * changes of the entry in the source: an older or equal revision is ignored. {@code deleted}: the entry is gone from the source,
 * only {@code id}, {@code sourceId} and {@code revision} are set then. All-day appointments start at 00:00 local time, {@code end}
 * being the last day.
 */
public record SourceAppointmentEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long revision,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime start,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime end,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) boolean allDay,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String location,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description) {
}
