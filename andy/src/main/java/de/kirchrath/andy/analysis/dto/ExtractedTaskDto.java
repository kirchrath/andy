package de.kirchrath.andy.analysis.dto;

import java.time.OffsetDateTime;
import java.util.List;

import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** A task as the AI returns it. */
public record ExtractedTaskDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank String title,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime dueDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull AnalysisTaskPriorityDto priority,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<String> tags) {
}
