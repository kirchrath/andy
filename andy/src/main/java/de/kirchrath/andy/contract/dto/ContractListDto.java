package de.kirchrath.andy.contract.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** The running contracts first (the next cancellation date earliest, contracts without one last), then the terminated ones. */
public record ContractListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ContractDto> items) {
}
