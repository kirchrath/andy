package de.kirchrath.andy.project.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.project.dto.core.ProjectProposalEventDto;
import de.kirchrath.andy.project.services.CoreProjectProposalApplicationService;

/** Proposals of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreProjectProposalHandler {

    private final CoreProjectProposalApplicationService coreProjectProposalApplicationService;

    public CoreProjectProposalHandler(CoreProjectProposalApplicationService coreProjectProposalApplicationService) {
        this.coreProjectProposalApplicationService = coreProjectProposalApplicationService;
    }

    @KafkaListener(topics = "${app.kafka.topics.core-project}")
    public void handle(ProjectProposalEventDto event) {
        coreProjectProposalApplicationService.process(event);
    }
}
