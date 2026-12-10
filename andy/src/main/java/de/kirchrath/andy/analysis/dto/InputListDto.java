package de.kirchrath.andy.analysis.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record InputListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<InputListItemDto> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int totalPages,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalCount) {
}
