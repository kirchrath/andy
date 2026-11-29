package de.kirchrath.andy.core.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record InboundEventChangedDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id) {
}
