package de.kirchrath.andy.contract.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.contract.dto.project.ProjectEventDto;
import de.kirchrath.andy.contract.services.ProjectProjectionApplicationService;

/** Projects of andy-project; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class ProjectEventHandler {

    private final ProjectProjectionApplicationService projectProjectionApplicationService;

    public ProjectEventHandler(ProjectProjectionApplicationService projectProjectionApplicationService) {
        this.projectProjectionApplicationService = projectProjectionApplicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.project}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        projectProjectionApplicationService.process(event);
    }
}
