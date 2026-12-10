package de.kirchrath.andy.contract.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import de.kirchrath.andy.contract.api.ContractIntervalDto;
import de.kirchrath.andy.contract.api.NoticeUnitDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * What a member enters. The next cancellation date is computed from {@code startDate}, {@code durationMonths}, {@code noticeAmount}
 * and {@code noticeUnit} unless {@code cancellationDate} is given and still ahead. A missing {@code leadWeeks} is 4.
 */
public record ContractContentDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 200) String provider,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) String contractNumber,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate startDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Min(1) @Max(600) Integer durationMonths,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Min(0) @Max(999) Integer noticeAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) NoticeUnitDto noticeUnit,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin("0") @DecimalMax("999999999999.99") BigDecimal costAmount,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Pattern(regexp = "[A-Z]{3}") String costCurrency,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ContractIntervalDto costInterval,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate cancellationDate,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Min(0) @Max(52) Integer leadWeeks) {
}
