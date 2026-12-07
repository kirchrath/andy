package de.kirchrath.andy.project.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisProjectEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.project.services.ProjectApplicationService;

/** The projects the analysis proposes for the inputs of the tenant. */
@Component
public class AnalysisProjectEventHandler {

    private final ProjectApplicationService applicationService;

    public AnalysisProjectEventHandler(ProjectApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-project}",
            retryTopic = "${app.kafka.topics.analysis-project-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-project}")
    public void handle(AnalysisProjectEventDto event) {
        applicationService.createProposal(event);
    }
}
