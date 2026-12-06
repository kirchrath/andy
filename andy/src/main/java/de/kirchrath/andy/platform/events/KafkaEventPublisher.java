package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventPublisher;

import java.util.UUID;

import org.springframework.kafka.core.KafkaTemplate;

/** Sends the events to Kafka (server edition) and waits until Kafka has them. */
public class KafkaEventPublisher implements EventPublisher {

    private final KafkaTemplate<UUID, Object> kafkaTemplate;

    public KafkaEventPublisher(KafkaTemplate<UUID, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publish(String topic, UUID key, Object event) {
        kafkaTemplate.send(topic, key, event).join();
    }
}
