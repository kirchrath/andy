package de.kirchrath.andy.invoice.dto;

import java.util.UUID;

import de.kirchrath.andy.invoice.api.InvoiceDataDto;
import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

public record InvoiceDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InvoiceDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
