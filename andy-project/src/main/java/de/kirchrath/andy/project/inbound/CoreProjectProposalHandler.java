package de.kirchrath.andy.project.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.project.dto.core.ProjectProposalEventDto;
import de.kirchrath.andy.project.services.CoreProjectProposalApplicationService;

/** Proposals of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreProjectProposalHandler {

    private final CoreProjectProposalApplicationService coreProjectProposalApplicationService;

    public CoreProjectProposalHandler(CoreProjectProposalApplicationService coreProjectProposalApplicationService) {
        this.coreProjectProposalApplicationService = coreProjectProposalApplicationService;
    }

    @EventHandler(topics = "${app.kafka.topics.core-project}")
    public void handle(ProjectProposalEventDto event) {
        coreProjectProposalApplicationService.process(event);
    }
}
