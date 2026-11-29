package de.kirchrath.andy.appointment.services;

import de.kirchrath.andy.appointment.dto.AppointmentEventDto;

/** Published within the transaction after a appointment was created or changed; sent to Kafka and clients after commit. */
public record AppointmentChangedEvent(AppointmentEventDto appointment) {
}
