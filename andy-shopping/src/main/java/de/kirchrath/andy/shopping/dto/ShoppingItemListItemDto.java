package de.kirchrath.andy.shopping.dto;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record ShoppingItemListItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal quantity,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String unit,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String category,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String note,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ShoppingItemStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited) {
}
