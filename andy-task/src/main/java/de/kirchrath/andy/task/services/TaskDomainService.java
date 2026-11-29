package de.kirchrath.andy.task.services;

import java.time.OffsetDateTime;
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

import de.kirchrath.andy.task.converter.TaskConverter;
import de.kirchrath.andy.task.data.entity.LifeArea;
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
    private final TaskConverter taskConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public TaskDomainService(
            TaskRepository taskRepository,
            ProjectProjectionRepository projectProjectionRepository,
            TaskConverter taskConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.taskConverter = taskConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public TaskListDto listTasks(TaskStatusDto status, List<LifeAreaDto> areas, UUID project, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var lifeAreas = taskConverter.toAreas(areas);
        var tasks = findTasks(status, lifeAreas, project, pageRequest);
        return new TaskListDto(
                tasks.map(taskConverter::toListItemDto).getContent(), tasks.getTotalPages(), tasks.getTotalElements());
    }

    private Page<Task> findTasks(TaskStatusDto status, Set<LifeArea> areas, UUID project, Pageable pageable) {
        if (project == null) {
            return status == null
                    ? taskRepository.findByAreaIn(areas, pageable)
                    : taskRepository.findByStatusAndAreaIn(taskConverter.toEntity(status), areas, pageable);
        }
        return status == null
                ? taskRepository.findByAreaInAndProjectId(areas, project, pageable)
                : taskRepository.findByStatusAndAreaInAndProjectId(
                        taskConverter.toEntity(status), areas, project, pageable);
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
        var items = found.stream().map(taskConverter::toListItemDto).toList();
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
        return save(taskConverter.applyUpdate(task, update));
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
        return taskRepository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
    }

    private TaskDto save(Task task) {
        var saved = taskRepository.save(task);
        eventPublisher.publishEvent(new TaskChangedEvent(taskConverter.toEventDto(saved)));
        return taskConverter.toDto(saved);
    }
}
