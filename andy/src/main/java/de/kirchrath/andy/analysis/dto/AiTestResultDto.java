package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param ok      whether the provider answered
 * @param message the answer, or why there was none
 */
public record AiTestResultDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean ok,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String message) {
}
