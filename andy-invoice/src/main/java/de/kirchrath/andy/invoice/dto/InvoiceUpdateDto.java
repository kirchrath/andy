package de.kirchrath.andy.invoice.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * New data of an invoice; {@code version} is the version the client read (optimistic locking). A missing
 * {@code projectId} removes the project of the invoice, missing {@code tags} remove its tags (they are normalized).
 */
public record InvoiceUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 500) String issuer,
        @Size(max = 200) String invoiceNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @DecimalMin("0") BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(min = 3, max = 3) String currency,
        @Size(max = 10_000) String description,
        OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) List<String> tags,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
