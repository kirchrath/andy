package de.kirchrath.andy.alert.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.alert.converter.AlertConverter;
import de.kirchrath.andy.alert.data.entity.AlertSource;
import de.kirchrath.andy.alert.data.repository.AlertRepository;
import de.kirchrath.andy.alert.dto.kafka.KafkaAlertEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Turns the messages of foreign dead letter topics (from andy-kafka, without andy-core) into alerts. The id of an event
 * is fixed by cluster, topic, partition and offset, so a message that arrives twice is one alert.
 */
@Slf4j
@Service
@Transactional
public class KafkaAlertDomainService {

    private final AlertRepository alertRepository;
    private final AlertConverter alertConverter;
    private final ApplicationEventPublisher eventPublisher;

    public KafkaAlertDomainService(
            AlertRepository alertRepository, AlertConverter alertConverter, ApplicationEventPublisher eventPublisher) {
        this.alertRepository = alertRepository;
        this.alertConverter = alertConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(KafkaAlertEventDto event) {
        if (alertRepository.findBySourceAndSourceId(AlertSource.KAFKA, event.getId()).isPresent()) {
            log.debug("Ignored kafka alert {}; it was processed already", event.getId());
            return;
        }
        var alert = alertRepository.save(alertConverter.fromKafka(event));
        eventPublisher.publishEvent(new AlertChangedEvent(alertConverter.toEventDto(alert)));
    }
}
