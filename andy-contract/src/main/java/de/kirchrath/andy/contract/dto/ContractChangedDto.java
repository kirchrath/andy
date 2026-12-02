package de.kirchrath.andy.contract.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record ContractChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
