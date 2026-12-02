package de.kirchrath.andy.shopping.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** How many bought items were removed from the list. */
public record ShoppingItemRemovedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int removed) {
}
