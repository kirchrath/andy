package de.kirchrath.andy.appointment.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/** One tag of a appointment; no audit fields and no optimistic lock, the tags of a appointment are always replaced as a whole. */
public record AppointmentTag(@With @Id UUID id, UUID appointmentId, String tag) implements EntityWithId<AppointmentTag> {
}
