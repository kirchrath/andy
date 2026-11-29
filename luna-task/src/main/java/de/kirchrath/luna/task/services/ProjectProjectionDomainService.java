package de.kirchrath.luna.task.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.luna.task.converter.TaskConverter;
import de.kirchrath.luna.task.converter.ProjectProjectionConverter;
import de.kirchrath.luna.task.data.entity.ProjectStatus;
import de.kirchrath.luna.task.data.repository.TaskRepository;
import de.kirchrath.luna.task.data.repository.ProjectProjectionRepository;
import de.kirchrath.luna.task.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of luna-project. A rejected project is taken from the tasks that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final TaskRepository taskRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final TaskConverter taskConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            TaskRepository taskRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            TaskConverter taskConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.taskRepository = taskRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
        this.taskConverter = taskConverter;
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
            removeFromTasks(event);
        }
    }

    private void removeFromTasks(ProjectEventDto event) {
        taskRepository.findByProjectId(event.getId()).forEach(task -> {
            var saved = taskRepository.save(task.toBuilder().projectId(null).build());
            eventPublisher.publishEvent(new TaskChangedEvent(taskConverter.toEventDto(saved)));
        });
    }
}
