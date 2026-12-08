package de.kirchrath.andy.shopping.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** The open items (oldest first), then the checked ones (checked last first). */
public record ShoppingItemListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ShoppingItemDto> items) {
}
