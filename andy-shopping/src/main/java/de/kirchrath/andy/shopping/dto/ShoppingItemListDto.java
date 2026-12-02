package de.kirchrath.andy.shopping.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record ShoppingItemListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ShoppingItemListItemDto> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalCount) {
}
