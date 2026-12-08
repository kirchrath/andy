package de.kirchrath.andy.appointment.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.platform.api.ElementOriginDto;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code sourceId}: the id of the input or of the entry in the source the appointment came from. All-day appointments
 * start and end at 00:00 local time, {@code end} being the last day.
 */
public record AppointmentDataDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime start,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime end,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean allDay,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String location,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AppointmentStatusDto status,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) OffsetDateTime cancelledDate,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AppointmentSourceDto source,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID sourceId,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ElementOriginDto origin,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String triggeredBy,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean edited,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID projectId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags) {
}
