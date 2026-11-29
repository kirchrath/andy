package de.kirchrath.andy.appointment.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.dto.project.ProjectEventDto;
import de.kirchrath.andy.appointment.services.ProjectProjectionApplicationService;

/** Projects of andy-project; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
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
