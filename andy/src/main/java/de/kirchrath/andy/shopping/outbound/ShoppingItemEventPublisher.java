package de.kirchrath.andy.shopping.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.shopping.config.ShoppingTopicProperties;
import de.kirchrath.andy.shopping.services.ShoppingItemChangedEvent;

/** Publishes the full state of an item once its change is committed. */
@Component
public class ShoppingItemEventPublisher {

    private final EventPublisher eventPublisher;
    private final ShoppingTopicProperties topics;

    public ShoppingItemEventPublisher(EventPublisher eventPublisher, ShoppingTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ShoppingItemChangedEvent event) {
        eventPublisher.publish(topics.shoppingItem(), event.item().id(), event.item());
    }
}
