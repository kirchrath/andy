package de.kirchrath.andy.invoice.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Full state of a invoice, published on Kafka after every change. */
public record InvoiceEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InvoiceDataDto data) {
}
