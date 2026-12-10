package de.kirchrath.andy.analysis.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.analysis.config.AnalysisTopicProperties;
import de.kirchrath.andy.analysis.dto.AnalysisJobDto;
import de.kirchrath.andy.analysis.services.InputQueuedEvent;
import de.kirchrath.andy.platform.api.EventPublisher;

/** Gives the queued inputs to the workers once the planner has committed; a lost job is found again when its lease ends. */
@Component
public class AnalysisJobPublisher {

    private final EventPublisher eventPublisher;
    private final AnalysisTopicProperties topics;

    public AnalysisJobPublisher(EventPublisher eventPublisher, AnalysisTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(InputQueuedEvent event) {
        eventPublisher.publish(topics.analysisJob(), event.id(), new AnalysisJobDto(event.id()));
    }
}
