package de.kirchrath.andy.task.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.services.TaskApplicationService;

/** The tasks to cancel contracts. */
@Component
public class ContractTaskEventHandler {

    private final TaskApplicationService applicationService;

    public ContractTaskEventHandler(TaskApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.contract-task}",
            retryTopic = "${app.kafka.topics.contract-task-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.contract-task}")
    public void handle(ElementTaskEventDto event) {
        applicationService.applyFromElement(event, TaskSourceDto.CONTRACT);
    }
}
