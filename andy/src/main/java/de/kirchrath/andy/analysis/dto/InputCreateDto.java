package de.kirchrath.andy.analysis.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** A new input; {@code projectId} (an active project) is the project of all elements found in it, the AI decides without it. */
public record InputCreateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 10_000) String text,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId) {
}
