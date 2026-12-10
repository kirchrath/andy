package de.kirchrath.andy.analysis.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A contract the analysis found in an input; sent to the {@code contract} module. {@code id} is the id of the new contract (so a
 * delivery repeated by the event bus creates it only once), {@code inputId} the id of the input it came from. Only values that
 * are plausible are set.
 */
public record AnalysisContractEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID inputId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String provider,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String contractNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate startDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer durationMonths,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer noticeAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) AnalysisNoticeUnitDto noticeUnit,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal costAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String costCurrency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) AnalysisContractIntervalDto costInterval) {
}
