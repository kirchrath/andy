package de.kirchrath.andy.alert.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.alert.dto.kafka.KafkaAlertEventDto;

@Service
public class KafkaAlertApplicationService {

    private final KafkaAlertDomainService kafkaAlertDomainService;

    public KafkaAlertApplicationService(KafkaAlertDomainService kafkaAlertDomainService) {
        this.kafkaAlertDomainService = kafkaAlertDomainService;
    }

    public void process(KafkaAlertEventDto event) {
        kafkaAlertDomainService.process(event);
    }
}
