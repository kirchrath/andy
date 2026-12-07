package de.kirchrath.andy.appointment.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum AppointmentStatusDto {
    SCHEDULED,
    CANCELLED
}
