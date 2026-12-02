package de.kirchrath.andy.contract.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.contract.config.TopicProperties;
import de.kirchrath.andy.contract.dto.ContractEventDto;
import de.kirchrath.andy.contract.services.ContractChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a contract on its topic once its change is committed. */
@Slf4j
@Component
public class ContractEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public ContractEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ContractChangedEvent event) {
        var contract = event.contract();
        eventPublisher.publish(topicProperties.contract(), contract.id(), contract);
        log.debug("Published contract {} in version {}", contract.id(), contract.audit().version());
    }
}
