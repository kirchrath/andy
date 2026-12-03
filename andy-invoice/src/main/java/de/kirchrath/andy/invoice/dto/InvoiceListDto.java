package de.kirchrath.andy.invoice.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

public record InvoiceListDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<InvoiceListItemDto> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int totalPages,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalCount) {
}
