package de.kirchrath.andy.project.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.project.config.TopicProperties;
import de.kirchrath.andy.project.services.ProjectChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a project on its topic once its change is committed. */
@Slf4j
@Component
public class ProjectEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public ProjectEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ProjectChangedEvent event) {
        var project = event.project();
        eventPublisher.publish(topicProperties.project(), project.id(), project);
        log.debug("Published project {} in version {}", project.id(), project.audit().version());
    }
}
