package de.kirchrath.andy.task.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.source.api.SourceTaskEventDto;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.dto.TaskDto;
import de.kirchrath.andy.task.dto.TaskListItemDto;
import de.kirchrath.andy.task.dto.TaskUpdateDto;

@Component
public class TaskConverter {

    private final TaskMapper taskMapper;

    public TaskConverter(TaskMapper taskMapper) {
        this.taskMapper = taskMapper;
    }

    /** The data edited by a member; the task counts as edited from now on. */
    public Task applyUpdate(Task task, TaskUpdateDto update) {
        return task.toBuilder()
                .title(update.title())
                .description(update.description())
                .dueDate(update.dueDate())
                .priority(taskMapper.toEntity(update.priority()))
                .projectId(update.projectId())
                .edited(true)
                .build();
    }

    /** An open or done, unedited task of a calendar source; the id is the one the source made for the entry. */
    public Task toNewTask(SourceTaskEventDto event) {
        return applySource(Task.builder()
                .id(event.id())
                .source(TaskSource.CALENDAR)
                .sourceId(event.id())
                .originSourceId(event.sourceId())
                .triggeredBy(event.triggeredBy())
                .status(TaskStatus.OPEN), event);
    }

    /** The content of a task overwritten by the newer version of its calendar source. */
    public Task applySource(Task task, SourceTaskEventDto event) {
        return applySource(task.toBuilder(), event);
    }

    private static Task applySource(Task.TaskBuilder builder, SourceTaskEventDto event) {
        return builder
                .sourceRevision(event.revision())
                .title(event.title())
                .description(event.description())
                .dueDate(event.dueDate())
                .priority(TaskPriority.valueOf(event.priority().name()))
                .build();
    }

    /** The open task of an element (contract, invoice); the id is the one the element made for it. */
    public Task toNewTask(ElementTaskEventDto event, TaskSource source) {
        return applyElement(Task.builder()
                .id(event.id())
                .source(source)
                .sourceId(event.sourceId())
                .triggeredBy(event.triggeredBy())
                .priority(TaskPriority.NORMAL)
                .status(TaskStatus.OPEN), event);
    }

    /** The content of an unedited task of an element, overwritten by the newer state of the element. */
    public Task applyElement(Task task, ElementTaskEventDto event) {
        return applyElement(task.toBuilder(), event);
    }

    private static Task applyElement(Task.TaskBuilder builder, ElementTaskEventDto event) {
        return builder.title(event.title()).description(event.description()).dueDate(event.dueDate()).build();
    }

    /** An open, unedited task of a manual input; the id comes from the event. */
    public Task toNewTask(AnalysisTaskEventDto event) {
        return Task.builder()
                .id(event.id())
                .source(event.origin() == null ? TaskSource.MANUAL : TaskSource.MAIL)
                .sourceId(event.inputId())
                .originSourceId(event.origin() == null ? null : event.origin().sourceId())
                .originFrom(event.origin() == null ? null : event.origin().from())
                .originSubject(event.origin() == null ? null : event.origin().subject())
                .triggeredBy(event.triggeredBy())
                .projectId(event.projectId())
                .title(event.title())
                .description(event.description())
                .dueDate(event.dueDate())
                .priority(TaskPriority.valueOf(event.priority().name()))
                .status(TaskStatus.OPEN)
                .build();
    }

    public TaskDto toDto(Task task) {
        return taskMapper.toDto(task);
    }

    public TaskEventDto toEventDto(Task task) {
        return taskMapper.toEventDto(task);
    }

    public TaskListItemDto toListItemDto(Task task) {
        return taskMapper.toListItemDto(task);
    }

    public TaskSource toEntity(TaskSourceDto source) {
        return taskMapper.toEntity(source);
    }

    public TaskStatus toEntity(TaskStatusDto status) {
        return taskMapper.toEntity(status);
    }
}
