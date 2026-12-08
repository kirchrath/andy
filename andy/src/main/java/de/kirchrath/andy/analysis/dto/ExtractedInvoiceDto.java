package de.kirchrath.andy.analysis.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** An invoice as the AI returns it; everything but the sender may be missing or implausible (the publisher drops it then). */
public record ExtractedInvoiceDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String sender,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String invoiceNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String currency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate invoiceDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dueDate) {
}
