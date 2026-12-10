package de.kirchrath.andy.appointment.converter;

import java.time.OffsetDateTime;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.source.api.SourceAppointmentEventDto;
import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentListItemDto;
import de.kirchrath.andy.appointment.dto.AppointmentUpdateDto;

@Component
public class AppointmentConverter {

    private final AppointmentMapper appointmentMapper;

    public AppointmentConverter(AppointmentMapper appointmentMapper) {
        this.appointmentMapper = appointmentMapper;
    }

    /** A scheduled, unedited appointment of a manual input; the id comes from the event. An end before the start is dropped. */
    public Appointment toNewAppointment(AnalysisAppointmentEventDto event) {
        var end = event.end() != null && event.end().isBefore(event.start()) ? null : event.end();
        return withTimes(Appointment.builder()
                .id(event.id())
                .source(event.origin() == null ? AppointmentSource.MANUAL : AppointmentSource.MAIL)
                .sourceId(event.inputId())
                .originSourceId(event.origin() == null ? null : event.origin().sourceId())
                .originFrom(event.origin() == null ? null : event.origin().from())
                .originSubject(event.origin() == null ? null : event.origin().subject())
                .triggeredBy(event.triggeredBy())
                .projectId(event.projectId())
                .title(event.title())
                .location(event.location())
                .description(event.description())
                .status(AppointmentStatus.SCHEDULED), event.start(), end, event.allDay());
    }

    /** A scheduled, unedited appointment of a calendar source; the id is the one the source made for the entry. */
    public Appointment toNewAppointment(SourceAppointmentEventDto event) {
        return applySource(Appointment.builder()
                .id(event.id())
                .source(AppointmentSource.CALENDAR)
                .sourceId(event.id())
                .originSourceId(event.sourceId())
                .triggeredBy(event.triggeredBy()), event);
    }

    /** The content of an appointment overwritten by the newer version of its calendar source. */
    public Appointment applySource(Appointment appointment, SourceAppointmentEventDto event) {
        return applySource(appointment.toBuilder(), event);
    }

    private static Appointment applySource(Appointment.AppointmentBuilder builder, SourceAppointmentEventDto event) {
        return withTimes(builder
                .sourceRevision(event.revision())
                .title(event.title())
                .location(event.location())
                .description(event.description())
                .status(AppointmentStatus.SCHEDULED)
                .cancelledDate(null), event.start(), event.end(), event.allDay());
    }

    /** The data edited by a member; the appointment counts as edited from now on. */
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

    /** An appointment is over at its end, without end at its start; an all-day appointment at the end of its last day. */
    private static Appointment withTimes(
            Appointment.AppointmentBuilder builder, OffsetDateTime start, OffsetDateTime end, boolean allDay) {
        var last = end == null ? start : end;
        return builder
                .start(start)
                .end(end)
                .allDay(allDay)
                .effectiveEnd(allDay ? last.plusDays(1) : last)
                .build();
    }
}
