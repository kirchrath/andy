package de.kirchrath.luna.core.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProjectProposalDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area) {
}
