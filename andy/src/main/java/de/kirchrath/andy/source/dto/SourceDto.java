package de.kirchrath.andy.source.dto;

import java.time.LocalDate;
import java.util.UUID;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** A source of the signed-in member; the password is never shown, only whether one is set. */
public record SourceDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) SourceTypeDto type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String url,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String host,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer port,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String username,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean passwordSet,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String mailbox,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate since,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
