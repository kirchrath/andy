package de.kirchrath.andy.analysis.dto;

import de.kirchrath.andy.analysis.api.AnalysisShoppingActionDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** An instruction for the shopping list as the AI returns it; a missing quantity is 1. */
public record ExtractedShoppingDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String text,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer quantity,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AnalysisShoppingActionDto action) {
}
