package de.kirchrath.andy.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Upcoming appointments are not over yet; past ones are. */
@Schema(enumAsRef = true)
public enum AppointmentPeriodDto {
    UPCOMING,
    PAST,
    ALL
}
