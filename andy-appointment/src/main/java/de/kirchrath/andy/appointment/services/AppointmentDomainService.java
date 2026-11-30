package de.kirchrath.andy.appointment.services;

import java.util.List;
import java.time.OffsetDateTime;
import java.util.Set;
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

import de.kirchrath.andy.appointment.converter.AppointmentConverter;
import de.kirchrath.andy.appointment.data.entity.LifeArea;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.ProjectStatus;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentListDto;
import de.kirchrath.andy.appointment.dto.AppointmentPeriodDto;
import de.kirchrath.andy.appointment.dto.AppointmentUpdateDto;
import de.kirchrath.andy.appointment.dto.LifeAreaDto;
import de.kirchrath.andy.appointment.exception.AppointmentEndBeforeStartException;
import de.kirchrath.andy.appointment.exception.ProjectNotAllowedException;
import de.kirchrath.andy.appointment.exception.AppointmentNotFoundException;
import de.kirchrath.andy.appointment.exception.AppointmentVersionConflictException;

@Service
@Transactional
public class AppointmentDomainService {

    private static final Sort EARLIEST_FIRST = Sort.by(Sort.Order.asc(Appointment::start));
    private static final Sort LATEST_FIRST = Sort.by(Sort.Order.desc(Appointment::start));
    private static final int SINGLE_PAGE = 1;

    private final AppointmentRepository appointmentRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final AppointmentTags appointmentTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final AppointmentConverter appointmentConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public AppointmentDomainService(
            AppointmentRepository appointmentRepository,
            ProjectProjectionRepository projectProjectionRepository,
            AppointmentTags appointmentTags,
            JdbcAggregateTemplate aggregateTemplate,
            AppointmentConverter appointmentConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.appointmentRepository = appointmentRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.appointmentTags = appointmentTags;
        this.aggregateTemplate = aggregateTemplate;
        this.appointmentConverter = appointmentConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** Upcoming appointments earliest first, past ones latest first. */
    @Transactional(readOnly = true)
    public AppointmentListDto listAppointments(
            AppointmentPeriodDto period, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        var now = timeProvider.now();
        var criteria = Criteria.where("area").in(appointmentConverter.toAreas(areas));
        criteria = switch (period) {
            case UPCOMING -> criteria.and("effectiveEnd").greaterThanOrEquals(now);
            case PAST -> criteria.and("effectiveEnd").lessThan(now);
            case ALL -> criteria;
        };
        if (project != null) {
            criteria = criteria.and("projectId").is(project);
        }
        if (tag != null) {
            var ids = appointmentTags.idsOf(tag);
            if (ids.isEmpty()) {
                return new AppointmentListDto(List.of(), 0, 0);
            }
            criteria = criteria.and("id").in(ids);
        }
        var appointments = aggregateTemplate.findAll(
                Query.query(criteria).sort(period == AppointmentPeriodDto.PAST ? LATEST_FIRST : EARLIEST_FIRST),
                Appointment.class, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        var items = appointmentTags.load(appointments.getContent()).stream()
                .map(appointmentConverter::toListItemDto).toList();
        return new AppointmentListDto(items, appointments.getTotalPages(), appointments.getTotalElements());
    }

    /** The tags of the appointments of the given areas, sorted, as suggestions for the tags of an appointment. */
    @Transactional(readOnly = true)
    public List<String> listTags(List<LifeAreaDto> areas) {
        var appointments = appointmentRepository.findByAreaIn(appointmentConverter.toAreas(areas), Pageable.unpaged());
        return appointmentTags.tagsOf(appointments.map(Appointment::id).getContent());
    }

    @Transactional(readOnly = true)
    public AppointmentListDto listAppointmentsInRange(
            OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        var lifeAreas = appointmentConverter.toAreas(areas);
        var found = project == null
                ? appointmentRepository.findByStartLessThanAndEffectiveEndGreaterThanAndAreaIn(
                        to, from, lifeAreas, EARLIEST_FIRST)
                : appointmentRepository.findByStartLessThanAndEffectiveEndGreaterThanAndAreaInAndProjectId(
                        to, from, lifeAreas, project, EARLIEST_FIRST);
        var items = appointmentTags.load(found).stream()
                .map(appointmentConverter::toListItemDto)
                .toList();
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
        checkProject(appointment, update.projectId());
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

    private PageRequest page(Pageable pageable, Sort sort) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    /** A project the appointment has already is always fine; a new one must be active and of its area. */
    private void checkProject(Appointment appointment, UUID projectId) {
        if (projectId == null || projectId.equals(appointment.projectId())) {
            return;
        }
        projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.area() == appointment.area() && project.status() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new ProjectNotAllowedException(projectId));
    }

    private Appointment findAppointment(UUID id) {
        return appointmentTags.load(appointmentRepository.findById(id).orElseThrow(() -> new AppointmentNotFoundException(id)));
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
