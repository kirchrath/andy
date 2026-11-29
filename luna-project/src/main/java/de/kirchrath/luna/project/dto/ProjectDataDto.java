package de.kirchrath.luna.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProjectDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProjectStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area) {
}
