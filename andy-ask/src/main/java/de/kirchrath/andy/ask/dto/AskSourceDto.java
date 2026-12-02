package de.kirchrath.andy.ask.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** An element the answer cites. */
public record AskSourceDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ElementKindDto kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title) {
}
