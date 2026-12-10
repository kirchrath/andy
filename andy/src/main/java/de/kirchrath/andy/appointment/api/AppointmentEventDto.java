package de.kirchrath.andy.appointment.api;

import java.util.UUID;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** Full state of an appointment, published on {@code andy_appointment_appointment} after every change; the key is its id. */
public record AppointmentEventDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AppointmentDataDto data) {
}
