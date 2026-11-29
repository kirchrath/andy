package de.kirchrath.luna.task.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.luna.task.dto.project.ProjectEventDto;
import de.kirchrath.luna.task.services.ProjectProjectionApplicationService;

/** Projects of luna-project; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class ProjectEventHandler {

    private final ProjectProjectionApplicationService projectProjectionApplicationService;

    public ProjectEventHandler(ProjectProjectionApplicationService projectProjectionApplicationService) {
        this.projectProjectionApplicationService = projectProjectionApplicationService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.project}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        projectProjectionApplicationService.process(event);
    }
}
