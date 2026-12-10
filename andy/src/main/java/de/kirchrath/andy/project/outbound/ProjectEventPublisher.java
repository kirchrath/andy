package de.kirchrath.andy.project.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.project.config.ProjectTopicProperties;
import de.kirchrath.andy.project.services.ProjectChangedEvent;

/** Publishes the full state of a project once its change is committed. */
@Component
public class ProjectEventPublisher {

    private final EventPublisher eventPublisher;
    private final ProjectTopicProperties topics;

    public ProjectEventPublisher(EventPublisher eventPublisher, ProjectTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ProjectChangedEvent event) {
        eventPublisher.publish(topics.project(), event.project().id(), event.project());
    }
}
