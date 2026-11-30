package de.kirchrath.andy.alert.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.alert.config.TopicProperties;
import de.kirchrath.andy.alert.dto.AlertEventDto;
import de.kirchrath.andy.alert.services.AlertChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a alert on its topic once its change is committed. */
@Slf4j
@Component
public class AlertEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public AlertEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(AlertChangedEvent event) {
        var alert = event.alert();
        eventPublisher.publish(topicProperties.alert(), alert.id(), alert);
        log.debug("Published alert {} in version {}", alert.id(), alert.audit().version());
    }
}
