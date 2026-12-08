package de.kirchrath.andy.contract.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.contract.config.ContractTopicProperties;
import de.kirchrath.andy.contract.services.ContractChangedEvent;
import de.kirchrath.andy.platform.api.EventPublisher;

/** Publishes the full state of a contract and its task to cancel once the change is committed. */
@Component
public class ContractEventPublisher {

    private final EventPublisher eventPublisher;
    private final ContractTopicProperties topics;

    public ContractEventPublisher(EventPublisher eventPublisher, ContractTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ContractChangedEvent event) {
        eventPublisher.publish(topics.contractContract(), event.contract().id(), event.contract());
        eventPublisher.publish(topics.contractTask(), event.task().id(), event.task());
    }
}
