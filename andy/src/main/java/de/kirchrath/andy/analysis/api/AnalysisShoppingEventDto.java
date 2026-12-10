package de.kirchrath.andy.analysis.api;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An instruction for the shopping list the analysis found in an input; sent to the {@code shopping} module. {@code id} derives
 * from the input and the position, so a delivery repeated by the event bus is applied only once.
 */
public record AnalysisShoppingEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID inputId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int quantity,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AnalysisShoppingActionDto action) {
}
