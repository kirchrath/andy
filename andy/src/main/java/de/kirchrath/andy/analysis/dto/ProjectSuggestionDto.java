package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** A new project as the AI proposes it. */
public record ProjectSuggestionDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description) {
}
