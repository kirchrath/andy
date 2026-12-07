package de.kirchrath.andy.appointment.services;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;

/** Raised inside the transaction after an appointment was created or changed; sent to Kafka and the clients after the commit. */
public record AppointmentChangedEvent(AppointmentEventDto appointment) {
}
