package de.kirchrath.andy.target.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A new target for the elements of {@code kind}. A CalDAV calendar ({@code type} missing or {@code CALDAV}) needs the https
 * {@code url}, the {@code username} and the {@code password}; a target at Google ({@code GOOGLE_CALENDAR} takes appointments,
 * {@code GOOGLE_TASKS} tasks) needs none of them and is connected afterwards.
 */
public record TargetCreateDto(
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) TargetTypeDto type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull TargetKindDto kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 2000) String url,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 255) String username,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 1000) String password) {
}
