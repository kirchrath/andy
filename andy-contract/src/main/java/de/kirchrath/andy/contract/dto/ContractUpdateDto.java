package de.kirchrath.andy.contract.dto;

import java.time.OffsetDateTime;
import java.util.List;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * New data of an contract; {@code version} is the version the client read (optimistic locking). A missing
 * {@code projectId} removes the project of the contract, missing {@code tags} remove its tags (they are normalized).
 */
public record ContractUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 500) String counterparty,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 500) String title,
        OffsetDateTime startDate,
        OffsetDateTime endDate,
        OffsetDateTime cancellationDeadline,
        @Size(max = 10_000) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) List<String> tags,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
