package de.kirchrath.andy.analysis.inbound;

import java.util.stream.IntStream;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.dto.AnalysisJobDto;
import de.kirchrath.andy.analysis.outbound.AnalysisTaskPublisher;
import de.kirchrath.andy.analysis.outbound.TaskExtractor;
import de.kirchrath.andy.analysis.services.InputAnalysisApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.platform.api.TimeProvider;

/**
 * The worker: analyzes the input of a job. The AI is called outside of any transaction, so no connection waits for it. A failed
 * analysis is not an error of the handler (that would retry it at once), it is noted at the input and tried again later.
 */
@Component
public class AnalysisJobHandler {

    private final InputAnalysisApplicationService applicationService;
    private final TaskExtractor taskExtractor;
    private final AnalysisTaskPublisher taskPublisher;
    private final TimeProvider timeProvider;

    public AnalysisJobHandler(InputAnalysisApplicationService applicationService, TaskExtractor taskExtractor,
            AnalysisTaskPublisher taskPublisher, TimeProvider timeProvider) {
        this.applicationService = applicationService;
        this.taskExtractor = taskExtractor;
        this.taskPublisher = taskPublisher;
        this.timeProvider = timeProvider;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-job}",
            retryTopic = "${app.kafka.topics.analysis-job-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-job}")
    public void handle(AnalysisJobDto job) {
        var request = applicationService.begin(job.id());
        if (request == null) {
            return;
        }
        try {
            var tasks = taskExtractor.extract(request, timeProvider.now());
            IntStream.range(0, tasks.size()).forEach(position -> taskPublisher.publish(job.id(), position, tasks.get(position)));
        } catch (RuntimeException e) {
            applicationService.fail(job.id(), String.valueOf(e.getMessage()));
            return;
        }
        applicationService.complete(job.id());
    }
}
