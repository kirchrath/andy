package de.kirchrath.andy.task.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.task.config.TopicProperties;
import de.kirchrath.andy.task.dto.TaskEventDto;
import de.kirchrath.andy.task.services.TaskChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a task on its topic once its change is committed. */
@Slf4j
@Component
public class TaskEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public TaskEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(TaskChangedEvent event) {
        var task = event.task();
        eventPublisher.publish(topicProperties.task(), task.id(), task);
        log.debug("Published task {} in version {}", task.id(), task.audit().version());
    }
}
