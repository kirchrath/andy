package de.kirchrath.luna.alert.services;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.luna.alert.converter.AlertConverter;
import de.kirchrath.luna.alert.data.entity.LifeArea;
import de.kirchrath.luna.alert.data.entity.Alert;
import de.kirchrath.luna.alert.data.entity.ProjectStatus;
import de.kirchrath.luna.alert.data.entity.AlertStatus;
import de.kirchrath.luna.alert.data.repository.ProjectProjectionRepository;
import de.kirchrath.luna.alert.data.repository.AlertRepository;
import de.kirchrath.luna.alert.dto.AlertDto;
import de.kirchrath.luna.alert.dto.AlertListDto;
import de.kirchrath.luna.alert.dto.AlertProjectUpdateDto;
import de.kirchrath.luna.alert.dto.AlertStatusDto;
import de.kirchrath.luna.alert.dto.LifeAreaDto;
import de.kirchrath.luna.alert.exception.ProjectNotAllowedException;
import de.kirchrath.luna.alert.exception.AlertNotFoundException;
import de.kirchrath.luna.alert.exception.AlertTransitionException;

@Service
@Transactional
public class AlertDomainService {

    /** Most severe first, then the newest. */
    private static final Sort LIST_ORDER =
            Sort.by(Sort.Order.asc(Alert::severityRank), Sort.Order.desc(Alert::createdDate));

    private final AlertRepository alertRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final AlertConverter alertConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public AlertDomainService(
            AlertRepository alertRepository,
            ProjectProjectionRepository projectProjectionRepository,
            AlertConverter alertConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.alertRepository = alertRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.alertConverter = alertConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** Without statuses the alerts of all statuses are listed, without areas those of all areas. */
    @Transactional(readOnly = true)
    public AlertListDto listAlerts(
            List<AlertStatusDto> statuses, List<LifeAreaDto> areas, UUID project, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var lifeAreas = alertConverter.toAreas(areas);
        var alerts = findAlerts(statuses, lifeAreas, project, pageRequest);
        return new AlertListDto(
                alerts.map(alertConverter::toListItemDto).getContent(), alerts.getTotalPages(),
                alerts.getTotalElements());
    }

    private Page<Alert> findAlerts(
            List<AlertStatusDto> statuses, Set<LifeArea> areas, UUID project, Pageable pageable) {
        if (project == null) {
            return statuses.isEmpty()
                    ? alertRepository.findByAreaIn(areas, pageable)
                    : alertRepository.findByStatusInAndAreaIn(alertConverter.toEntities(statuses), areas, pageable);
        }
        return statuses.isEmpty()
                ? alertRepository.findByAreaInAndProjectId(areas, project, pageable)
                : alertRepository.findByStatusInAndAreaInAndProjectId(
                        alertConverter.toEntities(statuses), areas, project, pageable);
    }

    @Transactional(readOnly = true)
    public AlertDto getAlert(UUID id) {
        return alertConverter.toDto(findAlert(id));
    }

    /** An open alert becomes acknowledged; a resolved one has to be reopened first. */
    public AlertDto acknowledgeAlert(UUID id) {
        var alert = findAlert(id);
        return switch (alert.status()) {
            case OPEN -> save(alert.toBuilder()
                    .status(AlertStatus.ACKNOWLEDGED)
                    .acknowledgedDate(timeProvider.now())
                    .build());
            case ACKNOWLEDGED -> alertConverter.toDto(alert);
            case RESOLVED -> throw new AlertTransitionException(id, alert.status().name(),
                    AlertStatus.ACKNOWLEDGED.name());
        };
    }

    public AlertDto resolveAlert(UUID id) {
        var alert = findAlert(id);
        if (alert.status() == AlertStatus.RESOLVED) {
            return alertConverter.toDto(alert);
        }
        return save(alert.toBuilder().status(AlertStatus.RESOLVED).resolvedDate(timeProvider.now()).build());
    }

    /** Reopening forgets when the alert was acknowledged and resolved. */
    public AlertDto reopenAlert(UUID id) {
        var alert = findAlert(id);
        if (alert.status() == AlertStatus.OPEN) {
            return alertConverter.toDto(alert);
        }
        return save(alert.toBuilder().status(AlertStatus.OPEN).acknowledgedDate(null).resolvedDate(null).build());
    }

    /** The project of an alert is set by the user only; a new one must be active and of the area of the alert. */
    public AlertDto updateAlertProject(UUID id, AlertProjectUpdateDto update) {
        var alert = findAlert(id);
        var projectId = update.projectId();
        if (projectId != null && !projectId.equals(alert.projectId())) {
            projectProjectionRepository.findByProjectId(projectId)
                    .filter(project -> project.area() == alert.area() && project.status() == ProjectStatus.ACTIVE)
                    .orElseThrow(() -> new ProjectNotAllowedException(projectId));
        }
        return save(alert.toBuilder().projectId(projectId).build());
    }

    private Alert findAlert(UUID id) {
        return alertRepository.findById(id).orElseThrow(() -> new AlertNotFoundException(id));
    }

    private AlertDto save(Alert alert) {
        var saved = alertRepository.save(alert);
        eventPublisher.publishEvent(new AlertChangedEvent(alertConverter.toEventDto(saved)));
        return alertConverter.toDto(saved);
    }
}
