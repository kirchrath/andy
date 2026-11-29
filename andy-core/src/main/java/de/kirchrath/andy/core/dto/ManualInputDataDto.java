package de.kirchrath.andy.core.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ManualInputDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 10_000)
        String text,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        LifeAreaDto area,

        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID projectId,

        AndyElementTypeDto typeHint) {
}
