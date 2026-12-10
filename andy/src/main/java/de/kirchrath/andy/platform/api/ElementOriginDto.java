package de.kirchrath.andy.platform.api;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Details of the input an element came from, shared by all modules: the source the input was read from ({@code sourceId},
 * missing once the source is deleted does not matter, it is only an id) and, for emails, sender and subject.
 */
public record ElementOriginDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) java.util.UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String from,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String subject) {
}
