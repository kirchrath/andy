package de.kirchrath.andy.platform.events;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;

/**
 * Sends the events to Kafka (server edition) with the tenant of the current context and the current user as headers and
 * waits until Kafka has them.
 */
public class KafkaEventPublisher implements EventPublisher {

    private final KafkaTemplate<UUID, Object> kafkaTemplate;
    private final TenantContext context;
    private final String header;
    private final CurrentUser currentUser;
    private final String userHeader;

    public KafkaEventPublisher(KafkaTemplate<UUID, Object> kafkaTemplate, TenantContext context, String header,
            CurrentUser currentUser, String userHeader) {
        this.kafkaTemplate = kafkaTemplate;
        this.context = context;
        this.header = header;
        this.currentUser = currentUser;
        this.userHeader = userHeader;
    }

    @Override
    public void publish(String topic, UUID key, Object event) {
        var record = new ProducerRecord<UUID, Object>(topic, key, event);
        context.current().ifPresent(tenantId ->
                record.headers().add(header, tenantId.toString().getBytes(StandardCharsets.UTF_8)));
        currentUser.id().ifPresent(user -> record.headers().add(userHeader, user.getBytes(StandardCharsets.UTF_8)));
        kafkaTemplate.send(record).join();
    }
}
