package de.kirchrath.andy.contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ContractDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ContractDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
