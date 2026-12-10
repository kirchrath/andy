package de.kirchrath.andy.target.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Whether signing in and opening the calendar worked; {@code message} says why not. */
public record TargetTestResultDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String message) {
}
