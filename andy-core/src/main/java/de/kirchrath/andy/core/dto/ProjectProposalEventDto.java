package de.kirchrath.andy.core.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A new project proposed by the analysis. {@code id} is the id the project gets in andy-project, so the elements of the
 * input can refer to it at once.
 */
public record ProjectProposalEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProjectProposalDataDto data) {
}
