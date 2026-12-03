package de.kirchrath.andy.contract.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Full state of a contract, published on Kafka after every change. */
public record ContractEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ContractDataDto data) {
}
