package de.kirchrath.andy.contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** The new content of a contract; {@code version} is the version the client read (optimistic locking). */
public record ContractUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Valid ContractContentDto content,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
