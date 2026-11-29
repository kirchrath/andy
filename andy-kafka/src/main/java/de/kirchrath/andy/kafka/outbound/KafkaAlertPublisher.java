package de.kirchrath.andy.kafka.outbound;

import java.util.UUID;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.kafka.config.TopicProperties;
import de.kirchrath.andy.kafka.dto.KafkaAlertEventDto;
import lombok.extern.slf4j.Slf4j;

/** Publishes a message of a foreign dead letter topic on Andy's Kafka; returns once the broker has it. */
@Slf4j
@Component
public class KafkaAlertPublisher {

    private final KafkaTemplate<UUID, KafkaAlertEventDto> kafkaTemplate;
    private final TopicProperties topicProperties;

    public KafkaAlertPublisher(KafkaTemplate<UUID, KafkaAlertEventDto> kafkaTemplate, TopicProperties topicProperties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicProperties = topicProperties;
    }

    public void publish(KafkaAlertEventDto event) {
        kafkaTemplate.send(topicProperties.alert(), event.id(), event).join();
        log.debug("Published alert {} of cluster {}", event.id(), event.data().cluster());
    }
}
