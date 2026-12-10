package de.kirchrath.andy.document.dto;

import java.util.UUID;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** The data of a file, without its content. */
public record DocumentDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) DocumentOwnerTypeDto ownerType,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID ownerId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String fileName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String contentType,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long size,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
