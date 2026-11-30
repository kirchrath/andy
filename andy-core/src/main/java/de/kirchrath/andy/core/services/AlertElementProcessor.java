package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.converter.AlertElementConverter;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.AlertElement;
import de.kirchrath.andy.core.data.repository.AlertElementRepository;
import de.kirchrath.andy.core.dto.AlertEventDataDto;
import de.kirchrath.andy.core.dto.AlertEventDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.Validator;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AlertElementProcessor extends ElementProcessor<AlertEventDataDto, AlertElement, AlertEventDto> {

    private final AlertElementRepository alertElementRepository;
    private final AlertElementConverter alertElementConverter;

    public AlertElementProcessor(
            TopicProperties topicProperties,
            PromptProperties promptProperties,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags,
            AlertElementRepository alertElementRepository,
            AlertElementConverter alertElementConverter) {
        super(AndyElementType.ALERT, topicProperties.alert(), promptProperties.alert(), new ParameterizedTypeReference<>() {
        }, elementQualificationClient, elementEventPublisher, validator, elementTags);
        this.alertElementRepository = alertElementRepository;
        this.alertElementConverter = alertElementConverter;
    }

    @Override
    protected AlertElement toEntity(UUID outboundEventId, AlertEventDataDto data) {
        return alertElementConverter.toEntity(outboundEventId, data);
    }

    @Override
    protected AlertElement save(AlertElement element) {
        return alertElementRepository.save(element);
    }

    @Override
    protected AlertEventDto toEventDto(OutboundEvent outboundEvent, AlertElement element) {
        return alertElementConverter.toEventDto(outboundEvent, element);
    }

    @Override
    protected AlertEventDataDto withNormalizedTags(AlertEventDataDto data) {
        return new AlertEventDataDto(data.title(), data.message(), data.severity(), data.affectedSystem(),
                elementTags().normalize(data.tags()));
    }

    @Override
    protected List<String> tagsOf(AlertEventDataDto data) {
        return data.tags();
    }
}
