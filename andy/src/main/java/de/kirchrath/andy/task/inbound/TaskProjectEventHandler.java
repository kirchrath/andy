package de.kirchrath.andy.task.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.task.services.TaskApplicationService;

/** Removes a rejected project from the tasks that still carry it and were not edited. */
@Component
public class TaskProjectEventHandler {

    private final TaskApplicationService applicationService;

    public TaskProjectEventHandler(TaskApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.project}",
            retryTopic = "${app.kafka.topics.task-project-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        if (event.data().status() == ProjectStatusDto.REJECTED) {
            applicationService.removeRejectedProject(event.id());
        }
    }
}
