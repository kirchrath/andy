package de.kirchrath.andy.alert.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.alert.converter.AlertConverter;
import de.kirchrath.andy.alert.converter.ProjectProjectionConverter;
import de.kirchrath.andy.alert.data.entity.ProjectStatus;
import de.kirchrath.andy.alert.data.repository.AlertRepository;
import de.kirchrath.andy.alert.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.alert.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of andy-project. A rejected project is taken from the alerts that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final AlertRepository alertRepository;
    private final AlertTags alertTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final AlertConverter alertConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            AlertRepository alertRepository,
            AlertTags alertTags,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            AlertConverter alertConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.alertRepository = alertRepository;
        this.alertTags = alertTags;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
        this.alertConverter = alertConverter;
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
            removeFromAlerts(event);
        }
    }

    private void removeFromAlerts(ProjectEventDto event) {
        alertTags.load(alertRepository.findByProjectId(event.getId())).forEach(alert -> {
            var saved = alertRepository.save(alert.toBuilder().projectId(null).build()).toBuilder().tags(alert.tags()).build();
            eventPublisher.publishEvent(new AlertChangedEvent(alertConverter.toEventDto(saved)));
        });
    }
}
