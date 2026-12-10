package de.kirchrath.andy.source.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Whether signing in and opening the mailbox worked; {@code message} says why not. */
public record SourceTestResultDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String message) {
}
