package de.kirchrath.andy.appointment.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.appointment.converter.AppointmentConverter;
import de.kirchrath.andy.appointment.converter.ProjectProjectionConverter;
import de.kirchrath.andy.appointment.data.entity.ProjectStatus;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.appointment.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.appointment.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of andy-project. A rejected project is taken from the appointments that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentTags appointmentTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final AppointmentConverter appointmentConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            AppointmentRepository appointmentRepository,
            AppointmentTags appointmentTags,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            AppointmentConverter appointmentConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.appointmentRepository = appointmentRepository;
        this.appointmentTags = appointmentTags;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
        this.appointmentConverter = appointmentConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(ProjectEventDto event) {
        var projection = projectProjectionRepository.findByProjectId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(projectProjectionConverter.fromEvent(event));
        } else if (projection.get().version() < event.getAudit().getVersion()) {
            projectProjectionRepository.save(projectProjectionConverter.applyEvent(projection.get(), event));
        } else {
            log.debug("Ignored project {} in version {}; version {} was processed already",
                    event.getId(), event.getAudit().getVersion(), projection.get().version());
            return;
        }
        if (projectProjectionConverter.fromEvent(event).status() == ProjectStatus.REJECTED) {
            removeFromAppointments(event);
        }
    }

    private void removeFromAppointments(ProjectEventDto event) {
        appointmentTags.load(appointmentRepository.findByProjectId(event.getId())).forEach(appointment -> {
            var saved = appointmentRepository.save(appointment.toBuilder().projectId(null).build()).toBuilder().tags(appointment.tags()).build();
            eventPublisher.publishEvent(new AppointmentChangedEvent(appointmentConverter.toEventDto(saved)));
        });
    }
}
