package de.kirchrath.andy.analysis.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An invoice the analysis found in an input; sent to the {@code invoice} module. {@code id} is the id of the new invoice (so a
 * delivery repeated by the event bus creates it only once), {@code inputId} the id of the input it came from. Only values that are
 * plausible are set.
 */
public record AnalysisInvoiceEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID inputId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String sender,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String invoiceNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String currency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate invoiceDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dueDate) {
}
