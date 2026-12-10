package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The decision of the AI on the project of an input: the id of an existing project or a proposal for a new one, usually
 * neither. {@code projectId} is text because the AI may return anything.
 */
public record ProjectDecisionDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ProjectSuggestionDto proposal) {
}
