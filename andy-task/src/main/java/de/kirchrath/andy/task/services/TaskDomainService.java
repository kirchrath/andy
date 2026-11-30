package de.kirchrath.andy.task.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.task.converter.TaskConverter;
import de.kirchrath.andy.task.data.entity.ProjectStatus;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.task.dto.LifeAreaDto;
import de.kirchrath.andy.task.dto.TaskDto;
import de.kirchrath.andy.task.dto.TaskListDto;
import de.kirchrath.andy.task.dto.TaskStatusDto;
import de.kirchrath.andy.task.dto.TaskUpdateDto;
import de.kirchrath.andy.task.exception.ProjectNotAllowedException;
import de.kirchrath.andy.task.exception.TaskNotFoundException;
import de.kirchrath.andy.task.exception.TaskVersionConflictException;

@Service
@Transactional
public class TaskDomainService {

    /** Due tasks first (tasks without due date last), then in the order they arrived. */
    private static final Sort LIST_ORDER =
            Sort.by(Sort.Order.asc(Task::dueDate).nullsLast(), Sort.Order.asc(Task::createdDate));

    private static final Sort DUE_ORDER = Sort.by(Sort.Order.asc("dueDate"), Sort.Order.asc("createdDate"));
    private static final int SINGLE_PAGE = 1;

    private final TaskRepository taskRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final TaskTags taskTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final TaskConverter taskConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public TaskDomainService(
            TaskRepository taskRepository,
            ProjectProjectionRepository projectProjectionRepository,
            TaskTags taskTags,
            JdbcAggregateTemplate aggregateTemplate,
            TaskConverter taskConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.taskTags = taskTags;
        this.aggregateTemplate = aggregateTemplate;
        this.taskConverter = taskConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public TaskListDto listTasks(
            TaskStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        var criteria = Criteria.where("area").in(taskConverter.toAreas(areas));
        if (status != null) {
            criteria = criteria.and("status").is(taskConverter.toEntity(status));
        }
        if (project != null) {
            criteria = criteria.and("projectId").is(project);
        }
        if (tag != null) {
            var ids = taskTags.idsOf(tag);
            if (ids.isEmpty()) {
                return new TaskListDto(List.of(), 0, 0);
            }
            criteria = criteria.and("id").in(ids);
        }
        var tasks = aggregateTemplate.findAll(Query.query(criteria).sort(LIST_ORDER), Task.class, pageRequest);
        var items = taskTags.load(tasks.getContent()).stream().map(taskConverter::toListItemDto).toList();
        return new TaskListDto(items, tasks.getTotalPages(), tasks.getTotalElements());
    }

    /** The tags of the tasks of the given areas, sorted, as suggestions for the tags of a task. */
    @Transactional(readOnly = true)
    public List<String> listTags(List<LifeAreaDto> areas) {
        var tasks = taskRepository.findByAreaIn(taskConverter.toAreas(areas), Pageable.unpaged());
        return taskTags.tagsOf(tasks.map(Task::id).getContent());
    }

    /** The tasks (open and done) that are due in [from, to), e.g. for the calendar; the earliest first, in one page. */
    @Transactional(readOnly = true)
    public TaskListDto listTasksDueInRange(OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        var lifeAreas = taskConverter.toAreas(areas);
        var found = project == null
                ? taskRepository.findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaIn(
                        from, to, lifeAreas, DUE_ORDER)
                : taskRepository.findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaInAndProjectId(
                        from, to, lifeAreas, project, DUE_ORDER);
        var items = taskTags.load(found).stream().map(taskConverter::toListItemDto).toList();
        return new TaskListDto(items, SINGLE_PAGE, items.size());
    }

    @Transactional(readOnly = true)
    public TaskDto getTask(UUID id) {
        return taskConverter.toDto(findTask(id));
    }

    public TaskDto updateTask(UUID id, TaskUpdateDto update) {
        var task = findTask(id);
        if (!task.version().equals(update.version())) {
            throw new TaskVersionConflictException(id, update.version(), task.version());
        }
        checkProject(task, update.projectId());
        return save(taskConverter.applyUpdate(task, update), update.tags());
    }

    public TaskDto completeTask(UUID id) {
        var task = findTask(id);
        if (task.status() == TaskStatus.DONE) {
            return taskConverter.toDto(task);
        }
        return save(task.toBuilder().status(TaskStatus.DONE).completedDate(timeProvider.now()).edited(true).build());
    }

    public TaskDto reopenTask(UUID id) {
        var task = findTask(id);
        if (task.status() == TaskStatus.OPEN) {
            return taskConverter.toDto(task);
        }
        return save(task.toBuilder().status(TaskStatus.OPEN).completedDate(null).edited(true).build());
    }

    /** A project the task has already is always fine; a new one must be active and of the area of the task. */
    private void checkProject(Task task, UUID projectId) {
        if (projectId == null || projectId.equals(task.projectId())) {
            return;
        }
        projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.area() == task.area() && project.status() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new ProjectNotAllowedException(projectId));
    }

    private Task findTask(UUID id) {
        return taskTags.load(taskRepository.findById(id).orElseThrow(() -> new TaskNotFoundException(id)));
    }

    private TaskDto save(Task task) {
        return save(task, task.tags());
    }

    private TaskDto save(Task task, List<String> tags) {
        var saved = taskTags.replace(taskRepository.save(task), tags);
        eventPublisher.publishEvent(new TaskChangedEvent(taskConverter.toEventDto(saved)));
        return taskConverter.toDto(saved);
    }
}
