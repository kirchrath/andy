package de.kirchrath.andy.ask.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** An item an answer rests on. */
public record AskSourceDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AskKindDto kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title) {
}
