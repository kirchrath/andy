package de.kirchrath.andy.contract.api;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code nextCancellationDate}: the last day to give notice for the next end of the term (the one set by a member while it is
 * still ahead, otherwise computed from start, duration and notice period). {@code deleted}: the contract was removed (the event is
 * the last one of the contract).
 */
public record ContractDataDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String provider,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String contractNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate startDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer durationMonths,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer noticeAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) NoticeUnitDto noticeUnit,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) BigDecimal costAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String costCurrency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ContractIntervalDto costInterval,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate nextCancellationDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean cancellationDateSetByMember,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int leadWeeks,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ContractStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate endDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean deleted) {
}
