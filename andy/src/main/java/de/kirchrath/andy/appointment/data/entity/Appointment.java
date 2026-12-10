package de.kirchrath.andy.appointment.data.entity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/**
 * An appointment of the tenant. All-day appointments start and end at 00:00 local time, {@code end} being the last day.
 * {@code effectiveEnd} is the moment the appointment is over (the end, without end the start, all-day the end of the last
 * day); it separates upcoming from past appointments. {@code source}, {@code sourceId}, {@code originFrom} and
 * {@code originSubject} tell where it came from; {@code edited} protects it from being overwritten by a newer version of its
 * source.
 */
@Builder(toBuilder = true)
public record Appointment(
        @With @Id UUID id,
        AppointmentSource source,
        UUID sourceId,
        Long sourceRevision,
        UUID originSourceId,
        String originFrom,
        String originSubject,
        String triggeredBy,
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
        UUID projectId,
        @Transient List<String> tags,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Appointment> {
}
