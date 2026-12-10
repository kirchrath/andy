package de.kirchrath.andy.invoice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What a member enters; {@code contractId} is a contract of the tenant. */
public record InvoiceContentDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String sender,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) String invoiceNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin("0") @DecimalMax("999999999999.99") BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Pattern(regexp = "[A-Z]{3}") String currency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate invoiceDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dueDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID contractId) {
}
