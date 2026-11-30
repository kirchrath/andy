package de.kirchrath.andy.appointment.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.appointment.config.TopicProperties;
import de.kirchrath.andy.appointment.dto.AppointmentEventDto;
import de.kirchrath.andy.appointment.services.AppointmentChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a appointment on its topic once its change is committed. */
@Slf4j
@Component
public class AppointmentEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public AppointmentEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(AppointmentChangedEvent event) {
        var appointment = event.appointment();
        eventPublisher.publish(topicProperties.appointment(), appointment.id(), appointment);
        log.debug("Published appointment {} in version {}", appointment.id(), appointment.audit().version());
    }
}
