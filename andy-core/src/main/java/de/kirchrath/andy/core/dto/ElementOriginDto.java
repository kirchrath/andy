package de.kirchrath.andy.core.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Where the input came from that an element was recognized in; sender and subject only for emails. */
public record ElementOriginDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InboundEventSourceDto source,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String from,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String subject) {
}
