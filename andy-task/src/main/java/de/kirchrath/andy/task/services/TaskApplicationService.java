package de.kirchrath.andy.task.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.task.dto.LifeAreaDto;
import de.kirchrath.andy.task.dto.TaskDto;
import de.kirchrath.andy.task.dto.TaskListDto;
import de.kirchrath.andy.task.dto.TaskStatusDto;
import de.kirchrath.andy.task.dto.TaskUpdateDto;

@Service
public class TaskApplicationService {

    private final TaskDomainService taskDomainService;

    public TaskApplicationService(TaskDomainService taskDomainService) {
        this.taskDomainService = taskDomainService;
    }

    public TaskListDto listTasks(
            TaskStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        return taskDomainService.listTasks(status, areas, project, tag, pageable);
    }

    public List<String> listTags(List<LifeAreaDto> areas) {
        return taskDomainService.listTags(areas);
    }

    public TaskListDto listTasksDueInRange(OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        return taskDomainService.listTasksDueInRange(from, to, areas, project);
    }

    public TaskDto getTask(UUID id) {
        return taskDomainService.getTask(id);
    }

    public TaskDto updateTask(UUID id, TaskUpdateDto update) {
        return taskDomainService.updateTask(id, update);
    }

    public TaskDto completeTask(UUID id) {
        return taskDomainService.completeTask(id);
    }

    public TaskDto reopenTask(UUID id) {
        return taskDomainService.reopenTask(id);
    }
}
