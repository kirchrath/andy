package de.kirchrath.andy.task.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.task.services.TaskApplicationService;

/** The tasks the analysis found in the inputs of the tenant. */
@Component
public class AnalysisTaskEventHandler {

    private final TaskApplicationService applicationService;

    public AnalysisTaskEventHandler(TaskApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-task}",
            retryTopic = "${app.kafka.topics.analysis-task-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-task}")
    public void handle(AnalysisTaskEventDto event) {
        applicationService.createFromAnalysis(event);
    }
}
