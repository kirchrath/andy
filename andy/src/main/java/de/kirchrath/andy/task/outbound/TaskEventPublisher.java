package de.kirchrath.andy.task.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.task.config.TaskTopicProperties;
import de.kirchrath.andy.task.services.TaskChangedEvent;

/** Publishes the full state of a task once its change is committed. */
@Component
public class TaskEventPublisher {

    private final EventPublisher eventPublisher;
    private final TaskTopicProperties topics;

    public TaskEventPublisher(EventPublisher eventPublisher, TaskTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(TaskChangedEvent event) {
        eventPublisher.publish(topics.task(), event.task().id(), event.task());
    }
}
