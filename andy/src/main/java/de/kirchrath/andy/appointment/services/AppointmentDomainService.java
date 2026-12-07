package de.kirchrath.andy.appointment.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.appointment.converter.AppointmentConverter;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentListDto;
import de.kirchrath.andy.appointment.dto.AppointmentPeriodDto;
import de.kirchrath.andy.appointment.dto.AppointmentUpdateDto;
import de.kirchrath.andy.appointment.exception.AppointmentEndBeforeStartException;
import de.kirchrath.andy.appointment.exception.AppointmentNotFoundException;
import de.kirchrath.andy.appointment.exception.AppointmentVersionConflictException;
import de.kirchrath.andy.platform.api.TimeProvider;

/** The appointments of the tenant of the context. */
@Service
@Transactional
public class AppointmentDomainService {

    private static final Sort EARLIEST_FIRST = Sort.by(Sort.Order.asc("start"), Sort.Order.asc("id"));
    private static final Sort LATEST_FIRST = Sort.by(Sort.Order.desc("start"), Sort.Order.asc("id"));
    private static final int SINGLE_PAGE = 1;

    private final AppointmentRepository appointmentRepository;
    private final AppointmentTags appointmentTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final AppointmentConverter appointmentConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public AppointmentDomainService(AppointmentRepository appointmentRepository, AppointmentTags appointmentTags,
            JdbcAggregateTemplate aggregateTemplate, AppointmentConverter appointmentConverter,
            TimeProvider timeProvider, ApplicationEventPublisher eventPublisher) {
        this.appointmentRepository = appointmentRepository;
        this.appointmentTags = appointmentTags;
        this.aggregateTemplate = aggregateTemplate;
        this.appointmentConverter = appointmentConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** Creates the appointment the analysis found; an event delivered again (same appointment id) changes nothing. */
    public void createFromAnalysis(AnalysisAppointmentEventDto event) {
        if (appointmentRepository.existsById(event.id())) {
            return;
        }
        save(appointmentConverter.toNewAppointment(event), event.tags());
    }

    /** Upcoming appointments (not over yet) earliest first, past ones latest first. */
    @Transactional(readOnly = true)
    public AppointmentListDto listAppointments(AppointmentPeriodDto period, String tag, Pageable pageable) {
        var now = timeProvider.now();
        var latestFirst = period == AppointmentPeriodDto.PAST;
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                latestFirst ? LATEST_FIRST : EARLIEST_FIRST);
        Page<Appointment> appointments;
        if (tag == null) {
            appointments = switch (period) {
                case UPCOMING -> appointmentRepository.findByEffectiveEndGreaterThanEqual(now, pageRequest);
                case PAST -> appointmentRepository.findByEffectiveEndLessThan(now, pageRequest);
                case ALL -> appointmentRepository.findAll(pageRequest);
            };
        } else {
            var ids = appointmentTags.idsOf(tag);
            if (ids.isEmpty()) {
                return new AppointmentListDto(List.of(), 0, 0);
            }
            var criteria = Criteria.where("id").in(ids);
            criteria = switch (period) {
                case UPCOMING -> criteria.and("effectiveEnd").greaterThanOrEquals(now);
                case PAST -> criteria.and("effectiveEnd").lessThan(now);
                case ALL -> criteria;
            };
            appointments = aggregateTemplate.findAll(Query.query(criteria), Appointment.class, pageRequest);
        }
        var items = appointmentTags.load(appointments.getContent()).stream()
                .map(appointmentConverter::toListItemDto).toList();
        return new AppointmentListDto(items, appointments.getTotalPages(), appointments.getTotalElements());
    }

    /** The tags of all appointments, sorted, as suggestions for the tags of an appointment. */
    @Transactional(readOnly = true)
    public List<String> listTags() {
        return appointmentTags.all();
    }

    /** The appointments that overlap [from, to), e.g. for the calendar; the earliest first, in one page. */
    @Transactional(readOnly = true)
    public AppointmentListDto listAppointmentsInRange(OffsetDateTime from, OffsetDateTime to) {
        var found = appointmentRepository.findByStartLessThanAndEffectiveEndGreaterThan(to, from, EARLIEST_FIRST);
        var items = appointmentTags.load(found).stream().map(appointmentConverter::toListItemDto).toList();
        return new AppointmentListDto(items, SINGLE_PAGE, items.size());
    }

    @Transactional(readOnly = true)
    public AppointmentDto getAppointment(UUID id) {
        return appointmentConverter.toDto(findAppointment(id));
    }

    public AppointmentDto updateAppointment(UUID id, AppointmentUpdateDto update) {
        if (update.end() != null && update.end().isBefore(update.start())) {
            throw new AppointmentEndBeforeStartException();
        }
        var appointment = findAppointment(id);
        if (!appointment.version().equals(update.version())) {
            throw new AppointmentVersionConflictException(id, update.version(), appointment.version());
        }
        return save(appointmentConverter.applyUpdate(appointment, update), update.tags());
    }

    public AppointmentDto cancelAppointment(UUID id) {
        var appointment = findAppointment(id);
        if (appointment.status() == AppointmentStatus.CANCELLED) {
            return appointmentConverter.toDto(appointment);
        }
        return save(appointment.toBuilder()
                .status(AppointmentStatus.CANCELLED)
                .cancelledDate(timeProvider.now())
                .edited(true)
                .build());
    }

    public AppointmentDto restoreAppointment(UUID id) {
        var appointment = findAppointment(id);
        if (appointment.status() == AppointmentStatus.SCHEDULED) {
            return appointmentConverter.toDto(appointment);
        }
        return save(appointment.toBuilder().status(AppointmentStatus.SCHEDULED).cancelledDate(null).edited(true).build());
    }

    private Appointment findAppointment(UUID id) {
        return appointmentTags.load(
                appointmentRepository.findById(id).orElseThrow(() -> new AppointmentNotFoundException(id)));
    }

    private AppointmentDto save(Appointment appointment) {
        return save(appointment, appointment.tags());
    }

    private AppointmentDto save(Appointment appointment, List<String> tags) {
        var saved = appointmentTags.replace(appointmentRepository.save(appointment), tags);
        eventPublisher.publishEvent(new AppointmentChangedEvent(appointmentConverter.toEventDto(saved)));
        return appointmentConverter.toDto(saved);
    }
}
