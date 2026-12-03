package de.kirchrath.andy.contract.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record ContractListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ContractListItemDto> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int totalPages,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalCount) {
}
