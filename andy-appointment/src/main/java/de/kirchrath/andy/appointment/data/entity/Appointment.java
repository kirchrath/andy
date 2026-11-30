package de.kirchrath.andy.appointment.data.entity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;

import lombok.Builder;
import lombok.With;

/**
 * An appointment. All-day appointments start and end at 00:00 local time, {@code end} being the last day.
 * {@code effectiveEnd} is the moment the appointment is over; it separates upcoming from past appointments.
 */
@Builder(toBuilder = true)
public record Appointment(
        @With @Id UUID id,
        AppointmentSource source,
        UUID sourceId,
        LifeArea area,
        UUID projectId,
        OriginSource originSource,
        String originFrom,
        String originSubject,
        String title,
        OffsetDateTime start,
        OffsetDateTime end,
        boolean allDay,
        String location,
        String description,
        OffsetDateTime effectiveEnd,
        AppointmentStatus status,
        OffsetDateTime cancelledDate,
        boolean edited,
        @Transient List<String> tags,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<Appointment> {
}
