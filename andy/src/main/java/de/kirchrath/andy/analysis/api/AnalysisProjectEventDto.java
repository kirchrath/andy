package de.kirchrath.andy.analysis.api;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A project the analysis proposes for an input; sent to the {@code project} module. {@code id} is the id of the new project
 * (the elements found in the input already carry it, a delivery repeated by the event bus creates it only once),
 * {@code inputId} the id of the input it came from.
 */
public record AnalysisProjectEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID inputId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description) {
}
