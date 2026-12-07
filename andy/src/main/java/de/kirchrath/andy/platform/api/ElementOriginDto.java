package de.kirchrath.andy.platform.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** Details of the input an element came from, shared by all modules; sender and subject only for emails. */
public record ElementOriginDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String from,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String subject) {
}
