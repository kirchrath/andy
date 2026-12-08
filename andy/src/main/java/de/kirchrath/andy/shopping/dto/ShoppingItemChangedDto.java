package de.kirchrath.andy.shopping.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that an item was created, changed or removed; they load the list via REST. */
public record ShoppingItemChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
