package de.kirchrath.andy.appointment.services;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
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
import de.kirchrath.andy.source.api.SourceAppointmentEventDto;
import de.kirchrath.andy.platform.api.ProjectLookup;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;
import java.util.ArrayList;

/** The appointments of the tenant of the context. */
@Service
@Transactional
public class AppointmentDomainService {

    private static final Sort EARLIEST_FIRST = Sort.by(Sort.Order.asc("start"), Sort.Order.asc("id"));
    private static final Sort LATEST_FIRST = Sort.by(Sort.Order.desc("start"), Sort.Order.asc("id"));
    private static final int SINGLE_PAGE = 1;

    private final AppointmentRepository appointmentRepository;
    private final AppointmentTags appointmentTags;
    private final ProjectLookup projectLookup;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final AppointmentConverter appointmentConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public AppointmentDomainService(AppointmentRepository appointmentRepository, AppointmentTags appointmentTags,
            ProjectLookup projectLookup, JdbcAggregateTemplate aggregateTemplate, AppointmentConverter appointmentConverter,
            TimeProvider timeProvider, ApplicationEventPublisher eventPublisher) {
        this.appointmentRepository = appointmentRepository;
        this.appointmentTags = appointmentTags;
        this.projectLookup = projectLookup;
        this.aggregateTemplate = aggregateTemplate;
        this.appointmentConverter = appointmentConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Creates the appointment the analysis found; an event delivered again (same appointment id) changes nothing, and neither does
     * an appointment with the title and the start of an existing one (the same appointment found in another input).
     */
    public void createFromAnalysis(AnalysisAppointmentEventDto event) {
        if (appointmentRepository.existsById(event.id())
                || appointmentRepository.existsByTitleIgnoreCaseAndStart(event.title(), event.start())) {
            return;
        }
        save(appointmentConverter.toNewAppointment(event), event.tags());
    }

    /**
     * Applies the appointment a calendar source read. An older or equal revision is ignored; a deleted entry cancels the
     * appointment, an edited appointment keeps its content otherwise (only the revision is noted).
     */
    public void applyFromSource(SourceAppointmentEventDto event) {
        var existing = appointmentRepository.findById(event.id()).map(appointmentTags::load);
        if (existing.isEmpty()) {
            if (!event.deleted()) {
                save(appointmentConverter.toNewAppointment(event), List.of());
            }
            return;
        }
        var appointment = existing.get();
        if (Objects.requireNonNullElse(appointment.sourceRevision(), 0L) >= event.revision()) {
            return;
        }
        if (event.deleted()) {
            if (appointment.status() == AppointmentStatus.SCHEDULED) {
                save(appointment.toBuilder().sourceRevision(event.revision())
                        .status(AppointmentStatus.CANCELLED).cancelledDate(timeProvider.now()).build());
            } else {
                save(appointment.toBuilder().sourceRevision(event.revision()).build());
            }
        } else if (appointment.edited()) {
            save(appointment.toBuilder().sourceRevision(event.revision()).build());
        } else {
            save(appointmentConverter.applySource(appointment, event));
        }
    }

    /** Upcoming appointments (not over yet) earliest first, past ones latest first. */
    @Transactional(readOnly = true)
    public AppointmentListDto listAppointments(AppointmentPeriodDto period, String tag, UUID project, Pageable pageable) {
        var now = timeProvider.now();
        var latestFirst = period == AppointmentPeriodDto.PAST;
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                latestFirst ? LATEST_FIRST : EARLIEST_FIRST);
        Page<Appointment> appointments;
        if (tag == null && project == null) {
            appointments = switch (period) {
                case UPCOMING -> appointmentRepository.findByEffectiveEndGreaterThanEqual(now, pageRequest);
                case PAST -> appointmentRepository.findByEffectiveEndLessThan(now, pageRequest);
                case ALL -> appointmentRepository.findAll(pageRequest);
            };
        } else {
            var conditions = new ArrayList<Criteria>();
            if (tag != null) {
                var ids = appointmentTags.idsOf(tag);
                if (ids.isEmpty()) {
                    return new AppointmentListDto(List.of(), 0, 0);
                }
                conditions.add(Criteria.where("id").in(ids));
            }
            if (project != null) {
                conditions.add(Criteria.where("projectId").is(project));
            }
            if (period == AppointmentPeriodDto.UPCOMING) {
                conditions.add(Criteria.where("effectiveEnd").greaterThanOrEquals(now));
            } else if (period == AppointmentPeriodDto.PAST) {
                conditions.add(Criteria.where("effectiveEnd").lessThan(now));
            }
            appointments = aggregateTemplate.findAll(
                    Query.query(Criteria.from(conditions)), Appointment.class, pageRequest);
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
        checkProject(appointment.projectId(), update.projectId());
        return save(appointmentConverter.applyUpdate(appointment, update), update.tags());
    }

    /** The project was rejected: the appointments that were not edited lose it. */
    public void removeRejectedProject(UUID projectId) {
        appointmentTags.load(appointmentRepository.findByProjectIdAndEditedFalse(projectId))
                .forEach(appointment -> save(appointment.toBuilder().projectId(null).build()));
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

    private void checkProject(UUID current, UUID wanted) {
        if (wanted != null && !wanted.equals(current) && !projectLookup.isActive(wanted)) {
            throw new ProjectUnavailableException(wanted);
        }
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

    /** All appointments as events, for the graph to be built anew. */
    @Transactional(readOnly = true)
    public List<AppointmentEventDto> events() {
        return appointmentTags.load(appointmentRepository.findAll()).stream().map(appointmentConverter::toEventDto).toList();
    }
}
