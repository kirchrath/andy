package de.kirchrath.andy.project.dto;

import java.util.UUID;

import de.kirchrath.andy.project.api.ProjectStatusDto;
import io.swagger.v3.oas.annotations.media.Schema;

public record ProjectListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProjectStatusDto status) {
}
