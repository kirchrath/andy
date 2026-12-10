package de.kirchrath.andy.task.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.task.services.TaskApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.source.api.SourceTaskEventDto;

/** The tasks the calendar sources of the tenant read. */
@Component
public class SourceTaskEventHandler {

    private final TaskApplicationService applicationService;

    public SourceTaskEventHandler(TaskApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.source-task}",
            retryTopic = "${app.kafka.topics.source-task-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.source-task}")
    public void handle(SourceTaskEventDto event) {
        applicationService.applyFromSource(event);
    }
}
