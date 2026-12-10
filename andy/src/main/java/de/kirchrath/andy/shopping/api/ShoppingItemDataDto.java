package de.kirchrath.andy.shopping.api;

import java.time.OffsetDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code deleted}: the item was removed from the list (the event is the last one of the item). */
public record ShoppingItemDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int quantity,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean checked,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime checkedDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted) {
}
