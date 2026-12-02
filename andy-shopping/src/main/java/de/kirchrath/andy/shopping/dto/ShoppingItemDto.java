package de.kirchrath.andy.shopping.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ShoppingItemDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ShoppingItemDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
