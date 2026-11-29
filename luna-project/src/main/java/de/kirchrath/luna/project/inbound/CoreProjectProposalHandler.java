package de.kirchrath.luna.project.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.luna.project.dto.core.ProjectProposalEventDto;
import de.kirchrath.luna.project.services.CoreProjectProposalApplicationService;

/** Proposals of luna-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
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
