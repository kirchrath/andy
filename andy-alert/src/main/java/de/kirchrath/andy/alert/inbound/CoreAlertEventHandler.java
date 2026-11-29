package de.kirchrath.andy.alert.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.alert.dto.core.AlertEventDto;
import de.kirchrath.andy.alert.services.CoreAlertApplicationService;

/** Alert events of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreAlertEventHandler {

    private final CoreAlertApplicationService coreAlertApplicationService;

    public CoreAlertEventHandler(CoreAlertApplicationService coreAlertApplicationService) {
        this.coreAlertApplicationService = coreAlertApplicationService;
    }

    @KafkaListener(topics = "${app.kafka.topics.core-alert}")
    public void handle(AlertEventDto event) {
        coreAlertApplicationService.process(event);
    }
}
