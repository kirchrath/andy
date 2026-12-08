package de.kirchrath.andy.target.dto;

import java.util.UUID;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** A target of the signed-in member; the password is never shown, only whether one is set (at Google: whether it is connected). */
public record TargetDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TargetTypeDto type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TargetKindDto kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String url,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String username,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean passwordSet,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean paused,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
