package de.kirchrath.andy.invoice.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record InvoiceDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InvoiceDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
