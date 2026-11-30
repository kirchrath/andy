package de.kirchrath.andy.kafka.outbound;


import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.kafka.config.TopicProperties;
import de.kirchrath.andy.kafka.dto.KafkaAlertEventDto;
import lombok.extern.slf4j.Slf4j;

/** Publishes a message of a foreign dead letter topic on Andy's Kafka; returns once the broker has it. */
@Slf4j
@Component
public class KafkaAlertPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public KafkaAlertPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    public void publish(KafkaAlertEventDto event) {
        eventPublisher.publish(topicProperties.alert(), event.id(), event);
        log.debug("Published alert {} of cluster {}", event.id(), event.data().cluster());
    }
}
