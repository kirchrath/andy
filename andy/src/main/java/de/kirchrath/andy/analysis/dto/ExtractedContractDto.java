package de.kirchrath.andy.analysis.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import de.kirchrath.andy.analysis.api.AnalysisContractIntervalDto;
import de.kirchrath.andy.analysis.api.AnalysisNoticeUnitDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** A contract as the AI returns it; everything but the title may be missing or implausible (the publisher drops it then). */
public record ExtractedContractDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String provider,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String contractNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate startDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer durationMonths,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer noticeAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) AnalysisNoticeUnitDto noticeUnit,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal costAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String costCurrency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) AnalysisContractIntervalDto costInterval) {
}
