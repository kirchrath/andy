package de.kirchrath.andy.core.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record ElementReferenceDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        AndyElementTypeDto type) {
}
