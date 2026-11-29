package de.kirchrath.andy.alert.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.alert.dto.kafka.KafkaAlertEventDto;
import de.kirchrath.andy.alert.services.KafkaAlertApplicationService;

/**
 * Messages of foreign dead letter topics from andy-kafka; failures are retried via the retry topic and end up in the
 * DLT (see KafkaConfig).
 */
@Component
public class KafkaAlertEventHandler {

    private final KafkaAlertApplicationService kafkaAlertApplicationService;

    public KafkaAlertEventHandler(KafkaAlertApplicationService kafkaAlertApplicationService) {
        this.kafkaAlertApplicationService = kafkaAlertApplicationService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.kafka-alert}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.kafka-alert}")
    public void handle(KafkaAlertEventDto event) {
        kafkaAlertApplicationService.process(event);
    }
}
