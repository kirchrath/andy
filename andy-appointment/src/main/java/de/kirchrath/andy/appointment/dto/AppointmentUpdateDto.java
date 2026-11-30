package de.kirchrath.andy.appointment.dto;

import java.time.OffsetDateTime;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * New data of an appointment; {@code version} is the version the client read (optimistic locking). A missing
 * {@code projectId} removes the project. All-day
 * appointments start and end at 00:00 local time, {@code end} being the last day.
 */
public record AppointmentUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 500) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull OffsetDateTime start,
        OffsetDateTime end,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean allDay,
        @Size(max = 500) String location,
        @Size(max = 10_000) String description,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) List<String> tags,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
}
