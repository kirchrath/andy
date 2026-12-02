package de.kirchrath.andy.shopping.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record ShoppingItemChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
