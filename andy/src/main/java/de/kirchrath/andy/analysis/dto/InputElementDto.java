package de.kirchrath.andy.analysis.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** An element the analysis found in an input: its type, its id (the id of the element in its module) and its title. */
public record InputElementDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ElementTypeDto type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title) {
}
