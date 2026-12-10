package de.kirchrath.andy.shopping.api;

import java.util.UUID;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** Full state of an item of the shopping list, published on {@code andy_shopping_item} after every change; the key is the id of the item. */
public record ShoppingItemEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ShoppingItemDataDto data) {
}
