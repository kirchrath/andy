package de.kirchrath.andy.analysis.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** A note as the AI returns it. */
public record ExtractedNoteDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String summary,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<String> tags) {
}
