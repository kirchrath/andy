package de.kirchrath.andy.contract.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that a contract was created, changed or removed; they load the list via REST. */
public record ContractChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
