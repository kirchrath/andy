package de.kirchrath.andy.core.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record NoteEventDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String summary,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<String> tags) {
}
