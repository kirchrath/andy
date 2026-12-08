package de.kirchrath.andy.invoice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** The new content of an invoice; {@code version} is the version the client read (optimistic locking). */
public record InvoiceUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Valid InvoiceContentDto content,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
