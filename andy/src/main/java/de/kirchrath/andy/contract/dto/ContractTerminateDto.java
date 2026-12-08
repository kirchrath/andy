package de.kirchrath.andy.contract.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** The day the contract ends after it was terminated. */
public record ContractTerminateDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LocalDate endDate) {
}
