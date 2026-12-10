package de.kirchrath.andy.admin.outbound;

import java.nio.charset.StandardCharsets;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.admin.config.HeaderProperties;
import de.kirchrath.andy.admin.config.TopicProperties;
import de.kirchrath.andy.admin.services.CurrentUser;
import de.kirchrath.andy.admin.services.TenantChangedEvent;

/**
 * Publishes the state of a tenant for andy once its change is committed, with the user that changed it in the header
 * {@code andy-user} (none for changes of the system).
 */
@Component
public class TenantEventPublisher {

    private final KafkaTemplate<Object, Object> kafkaTemplate;
    private final TopicProperties topicProperties;
    private final HeaderProperties headerProperties;
    private final CurrentUser currentUser;

    public TenantEventPublisher(KafkaTemplate<Object, Object> kafkaTemplate, TopicProperties topicProperties,
            HeaderProperties headerProperties, CurrentUser currentUser) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicProperties = topicProperties;
        this.headerProperties = headerProperties;
        this.currentUser = currentUser;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(TenantChangedEvent event) {
        var record = new ProducerRecord<Object, Object>(topicProperties.tenant(), event.tenant().id(), event.tenant());
        currentUser.id().ifPresent(user ->
                record.headers().add(headerProperties.user(), user.getBytes(StandardCharsets.UTF_8)));
        kafkaTemplate.send(record);
    }
}
