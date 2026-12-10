package de.kirchrath.andy.analysis.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An appointment the analysis found in an input; sent to the {@code appointment} module. {@code id} is the id of the new
 * appointment (so a delivery repeated by the event bus creates it only once), {@code inputId} the id of the input it came
 * from. All-day appointments start and end at 00:00 local time, {@code end} being the last day.
 */
public record AnalysisAppointmentEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID inputId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime start,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime end,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean allDay,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String location,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) de.kirchrath.andy.platform.api.ElementOriginDto origin) {
}
