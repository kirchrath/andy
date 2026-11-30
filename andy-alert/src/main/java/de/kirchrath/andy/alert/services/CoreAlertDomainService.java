package de.kirchrath.andy.alert.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.alert.converter.AlertConverter;
import de.kirchrath.andy.alert.data.entity.CoreAlertProjection;
import de.kirchrath.andy.alert.data.entity.Alert;
import de.kirchrath.andy.alert.data.entity.AlertSource;
import de.kirchrath.andy.alert.data.entity.ProjectStatus;
import de.kirchrath.andy.alert.data.repository.CoreAlertProjectionRepository;
import de.kirchrath.andy.alert.data.repository.AlertRepository;
import de.kirchrath.andy.alert.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.alert.dto.core.AlertEventDto;
import lombok.extern.slf4j.Slf4j;

/** Processes alert events of andy-core: only newer versions pass the projection and create or update the alert. */
@Slf4j
@Service
@Transactional
public class CoreAlertDomainService {

    private final CoreAlertProjectionRepository projectionRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final AlertRepository alertRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final AlertTags alertTags;
    private final AlertConverter alertConverter;
    private final ApplicationEventPublisher eventPublisher;

    public CoreAlertDomainService(
            CoreAlertProjectionRepository projectionRepository,
            ProjectProjectionRepository projectProjectionRepository,
            AlertRepository alertRepository,
            JdbcAggregateTemplate aggregateTemplate,
            AlertTags alertTags,
            AlertConverter alertConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectionRepository = projectionRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.alertRepository = alertRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.alertTags = alertTags;
        this.alertConverter = alertConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(AlertEventDto event) {
        var coreVersion = event.getAudit().getVersion();
        var projection = projectionRepository.findByCoreAlertId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(new CoreAlertProjection(null, event.getId(), coreVersion));
            publish(alertTags.replace(
                    alertRepository.save(alertConverter.fromCore(event, usableProject(event))), event.getData().getTags()));
            return;
        }
        if (projection.get().version() >= coreVersion) {
            log.debug("Ignored core alert {} in version {}; version {} was processed already",
                    event.getId(), coreVersion, projection.get().version());
            return;
        }
        projectionRepository.save(projection.get().withVersion(coreVersion));
        var alert = alertTags.load(alertRepository.findBySourceAndSourceId(AlertSource.CORE, event.getId()).orElseThrow());
        // Alerts are not edited by the user, so newer content of andy-core is always applied.
        publish(alertTags.replace(
                alertRepository.save(alertConverter.applyCore(alert, event)), event.getData().getTags()));
    }

    /** A project that was rejected already (its event can overtake the one of the alert) is not assigned. */
    private UUID usableProject(AlertEventDto event) {
        var projectId = event.getProjectId();
        if (projectId == null) {
            return null;
        }
        return projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.status() == ProjectStatus.REJECTED)
                .isPresent() ? null : projectId;
    }

    private void publish(Alert alert) {
        eventPublisher.publishEvent(new AlertChangedEvent(alertConverter.toEventDto(alert)));
    }
}
