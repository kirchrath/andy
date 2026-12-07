package de.kirchrath.andy.task.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import de.kirchrath.andy.task.data.entity.Task;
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
                .edited(true)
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

    public TaskStatus toEntity(TaskStatusDto status) {
        return taskMapper.toEntity(status);
    }
}
