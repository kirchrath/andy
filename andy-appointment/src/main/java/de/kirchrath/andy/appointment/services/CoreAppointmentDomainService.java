package de.kirchrath.andy.appointment.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.appointment.converter.AppointmentConverter;
import de.kirchrath.andy.appointment.data.entity.CoreAppointmentProjection;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.ProjectStatus;
import de.kirchrath.andy.appointment.data.repository.CoreAppointmentProjectionRepository;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.appointment.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.appointment.dto.core.AppointmentEventDto;
import lombok.extern.slf4j.Slf4j;

/** Processes appointment events of andy-core: only newer versions pass the projection and create or update the appointment. */
@Slf4j
@Service
@Transactional
public class CoreAppointmentDomainService {

    private final CoreAppointmentProjectionRepository projectionRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final AppointmentRepository appointmentRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final AppointmentTags appointmentTags;
    private final AppointmentConverter appointmentConverter;
    private final ApplicationEventPublisher eventPublisher;

    public CoreAppointmentDomainService(
            CoreAppointmentProjectionRepository projectionRepository,
            ProjectProjectionRepository projectProjectionRepository,
            AppointmentRepository appointmentRepository,
            JdbcAggregateTemplate aggregateTemplate,
            AppointmentTags appointmentTags,
            AppointmentConverter appointmentConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectionRepository = projectionRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.appointmentRepository = appointmentRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.appointmentTags = appointmentTags;
        this.appointmentConverter = appointmentConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(AppointmentEventDto event) {
        var coreVersion = event.getAudit().getVersion();
        var projection = projectionRepository.findByCoreAppointmentId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(new CoreAppointmentProjection(null, event.getId(), coreVersion));
            publish(appointmentTags.replace(
                    appointmentRepository.save(appointmentConverter.fromCore(event, usableProject(event))), event.getData().getTags()));
            return;
        }
        if (projection.get().version() >= coreVersion) {
            log.debug("Ignored core appointment {} in version {}; version {} was processed already",
                    event.getId(), coreVersion, projection.get().version());
            return;
        }
        projectionRepository.save(projection.get().withVersion(coreVersion));
        var appointment = appointmentTags.load(appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, event.getId()).orElseThrow());
        if (appointment.edited()) {
            log.debug("Kept edited appointment {}; core appointment {} version {} is not applied", appointment.id(), event.getId(),
                    coreVersion);
            return;
        }
        publish(appointmentTags.replace(
                appointmentRepository.save(appointmentConverter.applyCore(appointment, event, usableProject(event))), event.getData().getTags()));
    }

    /** A project that was rejected already (its event can overtake the one of the appointment) is not assigned. */
    private UUID usableProject(AppointmentEventDto event) {
        var projectId = event.getProjectId();
        if (projectId == null) {
            return null;
        }
        return projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.status() == ProjectStatus.REJECTED)
                .isPresent() ? null : projectId;
    }

    private void publish(Appointment appointment) {
        eventPublisher.publishEvent(new AppointmentChangedEvent(appointmentConverter.toEventDto(appointment)));
    }
}
