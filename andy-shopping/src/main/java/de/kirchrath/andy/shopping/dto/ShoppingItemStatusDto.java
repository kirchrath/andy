package de.kirchrath.andy.shopping.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum ShoppingItemStatusDto {
    OPEN,
    BOUGHT,
    REMOVED
}
