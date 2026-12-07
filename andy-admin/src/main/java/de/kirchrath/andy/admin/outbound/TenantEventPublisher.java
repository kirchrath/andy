package de.kirchrath.andy.admin.outbound;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.admin.config.TopicProperties;
import de.kirchrath.andy.admin.services.TenantChangedEvent;

/** Publishes the state of a tenant for andy once its change is committed. */
@Component
public class TenantEventPublisher {

    private final KafkaTemplate<Object, Object> kafkaTemplate;
    private final TopicProperties topicProperties;

    public TenantEventPublisher(KafkaTemplate<Object, Object> kafkaTemplate, TopicProperties topicProperties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(TenantChangedEvent event) {
        kafkaTemplate.send(topicProperties.tenant(), event.tenant().id(), event.tenant());
    }
}
