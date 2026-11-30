package de.kirchrath.andy.alert.services;

import java.util.List;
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

import de.kirchrath.andy.alert.converter.AlertConverter;
import de.kirchrath.andy.alert.data.entity.LifeArea;
import de.kirchrath.andy.alert.data.entity.Alert;
import de.kirchrath.andy.alert.data.entity.ProjectStatus;
import de.kirchrath.andy.alert.data.entity.AlertStatus;
import de.kirchrath.andy.alert.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.alert.data.repository.AlertRepository;
import de.kirchrath.andy.alert.dto.AlertDto;
import de.kirchrath.andy.alert.dto.AlertListDto;
import de.kirchrath.andy.alert.dto.AlertProjectUpdateDto;
import de.kirchrath.andy.alert.dto.AlertTagsUpdateDto;
import de.kirchrath.andy.alert.dto.AlertStatusDto;
import de.kirchrath.andy.alert.dto.LifeAreaDto;
import de.kirchrath.andy.alert.exception.ProjectNotAllowedException;
import de.kirchrath.andy.alert.exception.AlertNotFoundException;
import de.kirchrath.andy.alert.exception.AlertTransitionException;

@Service
@Transactional
public class AlertDomainService {

    /** Most severe first, then the newest. */
    private static final Sort LIST_ORDER =
            Sort.by(Sort.Order.asc(Alert::severityRank), Sort.Order.desc(Alert::createdDate));

    private final AlertRepository alertRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final AlertTags alertTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final AlertConverter alertConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public AlertDomainService(
            AlertRepository alertRepository,
            ProjectProjectionRepository projectProjectionRepository,
            AlertTags alertTags,
            JdbcAggregateTemplate aggregateTemplate,
            AlertConverter alertConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.alertRepository = alertRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.alertTags = alertTags;
        this.aggregateTemplate = aggregateTemplate;
        this.alertConverter = alertConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /** Without statuses the alerts of all statuses are listed, without areas those of all areas. */
    @Transactional(readOnly = true)
    public AlertListDto listAlerts(
            List<AlertStatusDto> statuses, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        var criteria = Criteria.where("area").in(alertConverter.toAreas(areas));
        if (!statuses.isEmpty()) {
            criteria = criteria.and("status").in(alertConverter.toEntities(statuses));
        }
        if (project != null) {
            criteria = criteria.and("projectId").is(project);
        }
        if (tag != null) {
            var ids = alertTags.idsOf(tag);
            if (ids.isEmpty()) {
                return new AlertListDto(List.of(), 0, 0);
            }
            criteria = criteria.and("id").in(ids);
        }
        var alerts = aggregateTemplate.findAll(
                Query.query(criteria).sort(LIST_ORDER), Alert.class,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        var items = alertTags.load(alerts.getContent()).stream().map(alertConverter::toListItemDto).toList();
        return new AlertListDto(items, alerts.getTotalPages(), alerts.getTotalElements());
    }

    /** The tags of the alerts of the given areas, sorted, as suggestions for the tags of an alert. */
    @Transactional(readOnly = true)
    public List<String> listTags(List<LifeAreaDto> areas) {
        var alerts = alertRepository.findByAreaIn(alertConverter.toAreas(areas), Pageable.unpaged());
        return alertTags.tagsOf(alerts.map(Alert::id).getContent());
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

    /** The tags of an alert are set by the user only (it is not an edit, alerts have no edited flag). */
    public AlertDto updateAlertTags(UUID id, AlertTagsUpdateDto update) {
        var alert = findAlert(id);
        return save(alert, update.tags());
    }

    private Alert findAlert(UUID id) {
        return alertTags.load(alertRepository.findById(id).orElseThrow(() -> new AlertNotFoundException(id)));
    }

    private AlertDto save(Alert alert) {
        return save(alert, alert.tags());
    }

    private AlertDto save(Alert alert, List<String> tags) {
        var saved = alertTags.replace(alertRepository.save(alert), tags);
        eventPublisher.publishEvent(new AlertChangedEvent(alertConverter.toEventDto(saved)));
        return alertConverter.toDto(saved);
    }
}
