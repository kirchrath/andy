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
    private final AppointmentConverter appointmentConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public AppointmentDomainService(
            AppointmentRepository appointmentRepository,
            ProjectProjectionRepository projectProjectionRepository,
            AppointmentConverter appointmentConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.appointmentRepository = appointmentRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.appointmentConverter = appointmentConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** Upcoming appointments earliest first, past ones latest first. */
    @Transactional(readOnly = true)
    public AppointmentListDto listAppointments(
            AppointmentPeriodDto period, List<LifeAreaDto> areas, UUID project, Pageable pageable) {
        var now = timeProvider.now();
        var lifeAreas = appointmentConverter.toAreas(areas);
        var appointments = project == null
                ? findAppointments(period, now, lifeAreas, pageable)
                : findAppointmentsOfProject(period, now, lifeAreas, project, pageable);
        return new AppointmentListDto(
                appointments.map(appointmentConverter::toListItemDto).getContent(), appointments.getTotalPages(),
                appointments.getTotalElements());
    }

    private Page<Appointment> findAppointments(
            AppointmentPeriodDto period, OffsetDateTime now, Set<LifeArea> areas, Pageable pageable) {
        return switch (period) {
            case UPCOMING -> appointmentRepository.findByEffectiveEndGreaterThanEqualAndAreaIn(
                    now, areas, page(pageable, EARLIEST_FIRST));
            case PAST -> appointmentRepository.findByEffectiveEndLessThanAndAreaIn(
                    now, areas, page(pageable, LATEST_FIRST));
            case ALL -> appointmentRepository.findByAreaIn(areas, page(pageable, EARLIEST_FIRST));
        };
    }

    private Page<Appointment> findAppointmentsOfProject(
            AppointmentPeriodDto period, OffsetDateTime now, Set<LifeArea> areas, UUID project, Pageable pageable) {
        return switch (period) {
            case UPCOMING -> appointmentRepository.findByEffectiveEndGreaterThanEqualAndAreaInAndProjectId(
                    now, areas, project, page(pageable, EARLIEST_FIRST));
            case PAST -> appointmentRepository.findByEffectiveEndLessThanAndAreaInAndProjectId(
                    now, areas, project, page(pageable, LATEST_FIRST));
            case ALL -> appointmentRepository.findByAreaInAndProjectId(
                    areas, project, page(pageable, EARLIEST_FIRST));
        };
    }

    /** All appointments overlapping the range, e.g. a month of the calendar. */
    @Transactional(readOnly = true)
    public AppointmentListDto listAppointmentsInRange(
            OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        var lifeAreas = appointmentConverter.toAreas(areas);
        var found = project == null
                ? appointmentRepository.findByStartLessThanAndEffectiveEndGreaterThanAndAreaIn(
                        to, from, lifeAreas, EARLIEST_FIRST)
                : appointmentRepository.findByStartLessThanAndEffectiveEndGreaterThanAndAreaInAndProjectId(
                        to, from, lifeAreas, project, EARLIEST_FIRST);
        var items = found
                .stream()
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
        return save(appointmentConverter.applyUpdate(appointment, update));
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
        return appointmentRepository.findById(id).orElseThrow(() -> new AppointmentNotFoundException(id));
    }

    private AppointmentDto save(Appointment appointment) {
        var saved = appointmentRepository.save(appointment);
        eventPublisher.publishEvent(new AppointmentChangedEvent(appointmentConverter.toEventDto(saved)));
        return appointmentConverter.toDto(saved);
    }
}
