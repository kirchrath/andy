package de.kirchrath.andy.invoice.api;

import java.util.UUID;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** Full state of an invoice, published on {@code andy_invoice_invoice} after every change; the key is the id of the invoice. */
public record InvoiceEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InvoiceDataDto data) {
}
