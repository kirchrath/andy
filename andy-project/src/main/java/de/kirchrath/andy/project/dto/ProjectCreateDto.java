package de.kirchrath.andy.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A manually created project, active at once. */
public record ProjectCreateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 10_000) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LifeAreaDto area) {
}
