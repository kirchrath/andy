package de.kirchrath.andy.analysis.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A task the analysis found in an input; sent to the {@code task} module. {@code id} is the id of the new task (so a
 * delivery repeated by the event bus creates it only once), {@code inputId} the id of the input it came from.
 */
public record AnalysisTaskEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID inputId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AnalysisTaskPriorityDto priority,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<String> tags,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) de.kirchrath.andy.platform.api.ElementOriginDto origin) {
}
