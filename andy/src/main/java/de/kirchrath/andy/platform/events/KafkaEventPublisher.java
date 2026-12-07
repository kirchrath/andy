package de.kirchrath.andy.platform.events;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;

/**
 * Sends the events to Kafka (server edition) with the tenant of the current context as header and waits until Kafka has
 * them.
 */
public class KafkaEventPublisher implements EventPublisher {

    private final KafkaTemplate<UUID, Object> kafkaTemplate;
    private final TenantContext context;
    private final String header;

    public KafkaEventPublisher(KafkaTemplate<UUID, Object> kafkaTemplate, TenantContext context, String header) {
        this.kafkaTemplate = kafkaTemplate;
        this.context = context;
        this.header = header;
    }

    @Override
    public void publish(String topic, UUID key, Object event) {
        var record = new ProducerRecord<UUID, Object>(topic, key, event);
        context.current().ifPresent(tenantId ->
                record.headers().add(header, tenantId.toString().getBytes(StandardCharsets.UTF_8)));
        kafkaTemplate.send(record).join();
    }
}
