package de.kirchrath.andy.target.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;
import de.kirchrath.andy.task.api.TaskEventDto;

/** The tasks of the tenant, to be copied to the targets of the members who triggered them. */
@Component
public class TargetTaskEventHandler {

    private final TargetSyncApplicationService applicationService;

    public TargetTaskEventHandler(TargetSyncApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.task}",
            retryTopic = "${app.kafka.topics.target-task-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.task}")
    public void handle(TaskEventDto event) {
        applicationService.collect(event);
    }
}
