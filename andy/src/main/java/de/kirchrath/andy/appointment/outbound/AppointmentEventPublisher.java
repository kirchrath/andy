package de.kirchrath.andy.appointment.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.appointment.config.AppointmentTopicProperties;
import de.kirchrath.andy.appointment.services.AppointmentChangedEvent;

/** Publishes the full state of an appointment once its change is committed. */
@Component
public class AppointmentEventPublisher {

    private final EventPublisher eventPublisher;
    private final AppointmentTopicProperties topics;

    public AppointmentEventPublisher(EventPublisher eventPublisher, AppointmentTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(AppointmentChangedEvent event) {
        eventPublisher.publish(topics.appointment(), event.appointment().id(), event.appointment());
    }
}
