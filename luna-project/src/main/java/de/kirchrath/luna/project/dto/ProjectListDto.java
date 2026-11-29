package de.kirchrath.luna.project.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProjectListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ProjectListItemDto> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int totalPages,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalCount) {
}
