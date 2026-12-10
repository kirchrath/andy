package de.kirchrath.andy.target.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * New settings of a target; the type and the kind stay; a CalDAV calendar needs {@code url} and {@code username}, a target at Google has none. Without a new {@code password} the one set before stays. {@code version} is the
 * version the client read (optimistic locking).
 */
public record TargetUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 2000) String url,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 255) String username,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 1000) String password,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean paused,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
