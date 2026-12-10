package de.kirchrath.andy.task.services;

import de.kirchrath.andy.task.api.TaskEventDto;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.source.api.SourceTaskEventDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.dto.TaskDto;
import de.kirchrath.andy.task.dto.TaskListDto;
import de.kirchrath.andy.task.dto.TaskUpdateDto;

@Service
public class TaskApplicationService {

    private final TaskDomainService taskDomainService;

    public TaskApplicationService(TaskDomainService taskDomainService) {
        this.taskDomainService = taskDomainService;
    }

    public void removeRejectedProject(UUID projectId) {
        taskDomainService.removeRejectedProject(projectId);
    }

    public TaskListDto listTasks(TaskStatusDto status, String tag, UUID project, Pageable pageable) {
        return taskDomainService.listTasks(status, tag, project, pageable);
    }

    public List<String> listTags() {
        return taskDomainService.listTags();
    }

    public TaskListDto listTasksDueInRange(OffsetDateTime from, OffsetDateTime to) {
        return taskDomainService.listTasksDueInRange(from, to);
    }

    public void createFromAnalysis(AnalysisTaskEventDto event) {
        taskDomainService.createFromAnalysis(event);
    }

    public void applyFromSource(SourceTaskEventDto event) {
        taskDomainService.applyFromSource(event);
    }

    public void applyFromElement(ElementTaskEventDto event, TaskSourceDto source) {
        taskDomainService.applyFromElement(event, source);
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

    public List<TaskEventDto> events() {
        return taskDomainService.events();
    }
}
