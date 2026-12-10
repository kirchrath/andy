package de.kirchrath.andy.admin.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record TenantListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<TenantListItemDto> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int totalPages,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalCount) {
}
