package de.kirchrath.andy.invoice.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record InvoiceDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String issuer,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String invoiceNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal amount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String currency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InvoiceStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime paidDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) InvoiceSourceDto source,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ElementOriginDto origin,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags) {
}
