package de.kirchrath.andy.shopping.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.shopping.config.TopicProperties;
import de.kirchrath.andy.shopping.dto.ShoppingItemEventDto;
import de.kirchrath.andy.shopping.services.ShoppingItemChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a shoppingItem on its topic once its change is committed. */
@Slf4j
@Component
public class ShoppingItemEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public ShoppingItemEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ShoppingItemChangedEvent event) {
        var shoppingItem = event.shoppingItem();
        eventPublisher.publish(topicProperties.shoppingItem(), shoppingItem.id(), shoppingItem);
        log.debug("Published shoppingItem {} in version {}", shoppingItem.id(), shoppingItem.audit().version());
    }
}
