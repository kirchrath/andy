package de.kirchrath.andy.invoice.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.invoice.config.TopicProperties;
import de.kirchrath.andy.invoice.dto.InvoiceEventDto;
import de.kirchrath.andy.invoice.services.InvoiceChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a invoice on its topic once its change is committed. */
@Slf4j
@Component
public class InvoiceEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public InvoiceEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(InvoiceChangedEvent event) {
        var invoice = event.invoice();
        eventPublisher.publish(topicProperties.invoice(), invoice.id(), invoice);
        log.debug("Published invoice {} in version {}", invoice.id(), invoice.audit().version());
    }
}
