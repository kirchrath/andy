package de.kirchrath.andy.appointment.converter;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import java.time.OffsetDateTime;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.entity.LifeArea;
import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentEventDto;
import de.kirchrath.andy.appointment.dto.AppointmentListItemDto;
import de.kirchrath.andy.appointment.dto.AppointmentUpdateDto;
import de.kirchrath.andy.appointment.dto.LifeAreaDto;
import de.kirchrath.andy.appointment.dto.core.AppointmentEventDataDto;

@Component
public class AppointmentConverter {

    private static final long ONE_DAY = 1;

    private final AppointmentMapper appointmentMapper;

    public AppointmentConverter(AppointmentMapper appointmentMapper) {
        this.appointmentMapper = appointmentMapper;
    }

    /** A new, unedited and scheduled appointment from an appointment event of andy-core. */
    public Appointment fromCore(de.kirchrath.andy.appointment.dto.core.AppointmentEventDto event, UUID projectId) {
        var origin = event.getOrigin();
        return applyCore(Appointment.builder()
                .source(AppointmentSource.CORE)
                .sourceId(event.getId())
                .originSource(origin == null ? null : appointmentMapper.toEntity(origin.getSource()))
                .originFrom(origin == null ? null : origin.getFrom())
                .originSubject(origin == null ? null : origin.getSubject())
                .area(appointmentMapper.toEntity(event.getArea()))
                .status(AppointmentStatus.SCHEDULED)
                .edited(false)
                .build(), event, projectId);
    }

    /** The data of a newer appointment event of andy-core; status, origin and audit stay. */
    public Appointment applyCore(Appointment appointment, de.kirchrath.andy.appointment.dto.core.AppointmentEventDto event, UUID projectId) {
        AppointmentEventDataDto data = event.getData();
        return withTimes(appointment.toBuilder()
                .title(data.getTitle())
                .location(data.getLocation())
                .description(data.getDescription())
                .projectId(projectId), data.getStart(), data.getEnd(), data.getAllDay());
    }

    /** The data edited by the user; the appointment counts as edited from now on. */
    public Appointment applyUpdate(Appointment appointment, AppointmentUpdateDto update) {
        return withTimes(appointment.toBuilder()
                .title(update.title())
                .location(update.location())
                .description(update.description())
                .projectId(update.projectId())
                .edited(true), update.start(), update.end(), update.allDay());
    }

    public AppointmentDto toDto(Appointment appointment) {
        return appointmentMapper.toDto(appointment);
    }

    public AppointmentEventDto toEventDto(Appointment appointment) {
        return appointmentMapper.toEventDto(appointment);
    }

    public AppointmentListItemDto toListItemDto(Appointment appointment) {
        return appointmentMapper.toListItemDto(appointment);
    }

    /**
     * An appointment is over at its end, without end at its start; an all-day appointment at the end of its last
     * day.
     */
    private Appointment withTimes(
            Appointment.AppointmentBuilder builder, OffsetDateTime start, OffsetDateTime end, boolean allDay) {
        var last = end == null ? start : end;
        return builder
                .start(start)
                .end(end)
                .allDay(allDay)
                .effectiveEnd(allDay ? last.plusDays(ONE_DAY) : last)
                .build();
    }

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(appointmentMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }
}
