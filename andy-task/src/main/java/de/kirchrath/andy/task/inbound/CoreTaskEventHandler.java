package de.kirchrath.andy.task.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.task.dto.core.TaskEventDto;
import de.kirchrath.andy.task.services.CoreTaskApplicationService;

/** Task events of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreTaskEventHandler {

    private final CoreTaskApplicationService coreTaskApplicationService;

    public CoreTaskEventHandler(CoreTaskApplicationService coreTaskApplicationService) {
        this.coreTaskApplicationService = coreTaskApplicationService;
    }

    @KafkaListener(topics = "${app.kafka.topics.core-task}")
    public void handle(TaskEventDto event) {
        coreTaskApplicationService.process(event);
    }
}
