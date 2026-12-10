package de.kirchrath.andy.notification.outbound;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.notification.services.NotificationRaisedEvent;
import de.kirchrath.andy.platform.api.NotificationDelivery;

/** Hands a committed notification to the ways of delivery; one that fails does not keep the others from delivering. */
@Component
public class NotificationDeliveryNotifier {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationDeliveryNotifier.class);

    private final List<NotificationDelivery> deliveries;

    public NotificationDeliveryNotifier(List<NotificationDelivery> deliveries) {
        this.deliveries = deliveries;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deliver(NotificationRaisedEvent event) {
        for (var delivery : deliveries) {
            try {
                delivery.deliver(event.recipient(), event.kind(), event.text());
            } catch (RuntimeException e) {
                LOGGER.warn("A notification could not be delivered: {}", e.toString());
            }
        }
    }
}
