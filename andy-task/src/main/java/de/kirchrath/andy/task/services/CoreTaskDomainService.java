package de.kirchrath.andy.task.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.task.converter.TaskConverter;
import de.kirchrath.andy.task.data.entity.CoreTaskProjection;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.ProjectStatus;
import de.kirchrath.andy.task.data.repository.CoreTaskProjectionRepository;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.task.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.task.dto.core.TaskEventDto;
import lombok.extern.slf4j.Slf4j;

/** Processes task events of andy-core: only newer versions pass the projection and create or update the task. */
@Slf4j
@Service
@Transactional
public class CoreTaskDomainService {

    private final CoreTaskProjectionRepository projectionRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final TaskRepository taskRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final TaskTags taskTags;
    private final TaskConverter taskConverter;
    private final ApplicationEventPublisher eventPublisher;

    public CoreTaskDomainService(
            CoreTaskProjectionRepository projectionRepository,
            ProjectProjectionRepository projectProjectionRepository,
            TaskRepository taskRepository,
            JdbcAggregateTemplate aggregateTemplate,
            TaskTags taskTags,
            TaskConverter taskConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectionRepository = projectionRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.taskRepository = taskRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.taskTags = taskTags;
        this.taskConverter = taskConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(TaskEventDto event) {
        var coreVersion = event.getAudit().getVersion();
        var projection = projectionRepository.findByCoreTaskId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(new CoreTaskProjection(null, event.getId(), coreVersion));
            publish(taskTags.replace(
                    taskRepository.save(taskConverter.fromCore(event, usableProject(event))), event.getData().getTags()));
            return;
        }
        if (projection.get().version() >= coreVersion) {
            log.debug("Ignored core task {} in version {}; version {} was processed already",
                    event.getId(), coreVersion, projection.get().version());
            return;
        }
        projectionRepository.save(projection.get().withVersion(coreVersion));
        var task = taskTags.load(taskRepository.findBySourceAndSourceId(TaskSource.CORE, event.getId()).orElseThrow());
        if (task.edited()) {
            log.debug("Kept edited task {}; core task {} version {} is not applied", task.id(), event.getId(),
                    coreVersion);
            return;
        }
        publish(taskTags.replace(
                taskRepository.save(taskConverter.applyCore(task, event, usableProject(event))), event.getData().getTags()));
    }

    /** A project that was rejected already (its event can overtake the one of the task) is not assigned. */
    private UUID usableProject(TaskEventDto event) {
        var projectId = event.getProjectId();
        if (projectId == null) {
            return null;
        }
        return projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.status() == ProjectStatus.REJECTED)
                .isPresent() ? null : projectId;
    }

    private void publish(Task task) {
        eventPublisher.publishEvent(new TaskChangedEvent(taskConverter.toEventDto(task)));
    }
}
