package de.kirchrath.andy.task.services;

import de.kirchrath.andy.task.api.TaskEventDto;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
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

import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.source.api.SourceTaskEventDto;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import de.kirchrath.andy.task.converter.TaskConverter;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.task.dto.TaskDto;
import de.kirchrath.andy.task.dto.TaskListDto;
import de.kirchrath.andy.task.dto.TaskUpdateDto;
import de.kirchrath.andy.task.exception.TaskNotFoundException;
import de.kirchrath.andy.task.exception.TaskVersionConflictException;
import de.kirchrath.andy.platform.api.ProjectLookup;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;
import java.util.ArrayList;

/** The tasks of the tenant of the context. */
@Service
@Transactional
public class TaskDomainService {

    /** Due tasks first (tasks without due date last), then in the order they arrived. */
    private static final Sort LIST_ORDER =
            Sort.by(Sort.Order.asc(Task::dueDate).nullsLast(), Sort.Order.asc(Task::createdDate));

    private static final Sort DUE_ORDER = Sort.by(Sort.Order.asc(Task::dueDate), Sort.Order.asc(Task::createdDate));
    private static final int SINGLE_PAGE = 1;

    private final TaskRepository taskRepository;
    private final TaskTags taskTags;
    private final ProjectLookup projectLookup;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final TaskConverter taskConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public TaskDomainService(TaskRepository taskRepository, TaskTags taskTags, ProjectLookup projectLookup,
            JdbcAggregateTemplate aggregateTemplate,
            TaskConverter taskConverter, TimeProvider timeProvider, ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.taskTags = taskTags;
        this.projectLookup = projectLookup;
        this.aggregateTemplate = aggregateTemplate;
        this.taskConverter = taskConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public TaskListDto listTasks(TaskStatusDto status, String tag, UUID project, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        Page<Task> tasks;
        if (tag == null && project == null) {
            tasks = status == null
                    ? taskRepository.findAll(pageRequest)
                    : taskRepository.findByStatus(taskConverter.toEntity(status), pageRequest);
        } else {
            var conditions = new ArrayList<Criteria>();
            if (tag != null) {
                var ids = taskTags.idsOf(tag);
                if (ids.isEmpty()) {
                    return new TaskListDto(List.of(), 0, 0);
                }
                conditions.add(Criteria.where("id").in(ids));
            }
            if (project != null) {
                conditions.add(Criteria.where("projectId").is(project));
            }
            if (status != null) {
                conditions.add(Criteria.where("status").is(taskConverter.toEntity(status)));
            }
            tasks = aggregateTemplate.findAll(Query.query(Criteria.from(conditions)), Task.class, pageRequest);
        }
        var items = taskTags.load(tasks.getContent()).stream().map(taskConverter::toListItemDto).toList();
        return new TaskListDto(items, tasks.getTotalPages(), tasks.getTotalElements());
    }

    /** The tags of all tasks, sorted, as suggestions for the tags of a task. */
    @Transactional(readOnly = true)
    public List<String> listTags() {
        return taskTags.all();
    }

    /** The tasks (open and done) that are due in [from, to), e.g. for the calendar; the earliest first, in one page. */
    @Transactional(readOnly = true)
    public TaskListDto listTasksDueInRange(OffsetDateTime from, OffsetDateTime to) {
        var found = taskRepository.findByDueDateGreaterThanEqualAndDueDateLessThan(from, to, DUE_ORDER);
        var items = taskTags.load(found).stream().map(taskConverter::toListItemDto).toList();
        return new TaskListDto(items, SINGLE_PAGE, items.size());
    }

    /** Creates the task the analysis found; an event delivered again (same task id) changes nothing. */
    public void createFromAnalysis(AnalysisTaskEventDto event) {
        if (taskRepository.existsById(event.id())) {
            return;
        }
        save(taskConverter.toNewTask(event), event.tags());
    }

    /**
     * Applies the task a calendar source read. An older or equal revision is ignored; a deleted entry completes the task,
     * an edited task keeps its content otherwise (only the revision is noted).
     */
    public void applyFromSource(SourceTaskEventDto event) {
        var existing = taskRepository.findById(event.id()).map(taskTags::load);
        if (existing.isEmpty()) {
            if (!event.deleted()) {
                save(withStatus(taskConverter.toNewTask(event), event.completed()));
            }
            return;
        }
        var task = existing.get();
        if (Objects.requireNonNullElse(task.sourceRevision(), 0L) >= event.revision()) {
            return;
        }
        if (event.deleted()) {
            save(withStatus(task.toBuilder().sourceRevision(event.revision()).build(), true));
        } else if (task.edited()) {
            save(task.toBuilder().sourceRevision(event.revision()).build());
        } else {
            save(withStatus(taskConverter.applySource(task, event), event.completed()));
        }
    }

    /**
     * Applies the task of an element (cancel a contract, pay an invoice): a closed one completes the task, otherwise the task is
     * created or, if no member edited it, brought up to date (and reopened if it was completed because the element was closed).
     */
    public void applyFromElement(ElementTaskEventDto event, TaskSourceDto sourceDto) {
        var source = taskConverter.toEntity(sourceDto);
        var existing = taskRepository.findById(event.id()).map(taskTags::load);
        if (existing.isEmpty()) {
            if (!event.closed()) {
                save(taskConverter.toNewTask(event, source), List.of());
            }
            return;
        }
        var task = existing.get();
        if (task.edited()) {
            if (!event.closed() && startsNewTerm(task, event)) {
                save(withStatus(taskConverter.applyElement(task, event).toBuilder().edited(false).build(), false));
            }
            return;
        }
        save(event.closed() ? withStatus(task, true) : withStatus(taskConverter.applyElement(task, event), false));
    }

    /** A member completed the task and the element now asks for it at a later date, e.g. the contract renewed: it starts over. */
    private static boolean startsNewTerm(Task task, ElementTaskEventDto event) {
        return task.status() == TaskStatus.DONE && task.dueDate() != null && event.dueDate() != null
                && event.dueDate().isAfter(task.dueDate());
    }

    private Task withStatus(Task task, boolean done) {
        if (done == (task.status() == TaskStatus.DONE)) {
            return task;
        }
        return done
                ? task.toBuilder().status(TaskStatus.DONE).completedDate(timeProvider.now()).build()
                : task.toBuilder().status(TaskStatus.OPEN).completedDate(null).build();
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
        checkProject(task.projectId(), update.projectId());
        return save(taskConverter.applyUpdate(task, update), update.tags());
    }

    /** The project was rejected: the tasks that were not edited lose it. */
    public void removeRejectedProject(UUID projectId) {
        taskTags.load(taskRepository.findByProjectIdAndEditedFalse(projectId))
                .forEach(task -> save(task.toBuilder().projectId(null).build()));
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

    private void checkProject(UUID current, UUID wanted) {
        if (wanted != null && !wanted.equals(current) && !projectLookup.isActive(wanted)) {
            throw new ProjectUnavailableException(wanted);
        }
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

    /** All tasks as events, for the graph to be built anew. */
    @Transactional(readOnly = true)
    public List<TaskEventDto> events() {
        return taskTags.load(taskRepository.findAll()).stream().map(taskConverter::toEventDto).toList();
    }
}
