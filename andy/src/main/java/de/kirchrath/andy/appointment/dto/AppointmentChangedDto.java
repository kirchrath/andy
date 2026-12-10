package de.kirchrath.andy.appointment.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that an appointment was created or changed; they load it via REST. */
public record AppointmentChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
