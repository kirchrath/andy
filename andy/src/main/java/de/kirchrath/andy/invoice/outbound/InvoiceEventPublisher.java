package de.kirchrath.andy.invoice.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.invoice.config.InvoiceTopicProperties;
import de.kirchrath.andy.invoice.services.InvoiceChangedEvent;
import de.kirchrath.andy.platform.api.EventPublisher;

/** Publishes the full state of an invoice and its task to cancel once the change is committed. */
@Component
public class InvoiceEventPublisher {

    private final EventPublisher eventPublisher;
    private final InvoiceTopicProperties topics;

    public InvoiceEventPublisher(EventPublisher eventPublisher, InvoiceTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(InvoiceChangedEvent event) {
        eventPublisher.publish(topics.invoiceInvoice(), event.invoice().id(), event.invoice());
        eventPublisher.publish(topics.invoiceTask(), event.task().id(), event.task());
    }
}
