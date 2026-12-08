package de.kirchrath.andy.invoice.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code deleted}: the invoice was removed (the event is the last one of the invoice). */
public record InvoiceDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String sender,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String invoiceNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String currency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate invoiceDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dueDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID contractId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InvoiceStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate paidDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted) {
}
