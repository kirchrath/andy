package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.converter.ContractElementConverter;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.ContractElement;
import de.kirchrath.andy.core.data.repository.ContractElementRepository;
import de.kirchrath.andy.core.dto.ContractEventDataDto;
import de.kirchrath.andy.core.dto.ContractEventDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.Validator;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ContractElementProcessor extends ElementProcessor<ContractEventDataDto, ContractElement, ContractEventDto> {

    private final ContractElementRepository contractElementRepository;
    private final ContractElementConverter contractElementConverter;

    public ContractElementProcessor(
            TopicProperties topicProperties,
            PromptProperties promptProperties,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags,
            ContractElementRepository contractElementRepository,
            ContractElementConverter contractElementConverter) {
        super(AndyElementType.CONTRACT, topicProperties.contract(), promptProperties.contract(), new ParameterizedTypeReference<>() {
        }, elementQualificationClient, elementEventPublisher, validator, elementTags);
        this.contractElementRepository = contractElementRepository;
        this.contractElementConverter = contractElementConverter;
    }

    @Override
    protected ContractElement toEntity(UUID outboundEventId, ContractEventDataDto data) {
        return contractElementConverter.toEntity(outboundEventId, data);
    }

    @Override
    protected ContractElement save(ContractElement element) {
        return contractElementRepository.save(element);
    }

    @Override
    protected ContractEventDto toEventDto(OutboundEvent outboundEvent, ContractElement element) {
        return contractElementConverter.toEventDto(outboundEvent, element);
    }

    @Override
    protected ContractEventDataDto withNormalizedTags(ContractEventDataDto data) {
        return new ContractEventDataDto(data.counterparty(), data.title(), data.startDate(), data.endDate(),
                data.cancellationDeadline(), data.description(), elementTags().normalize(data.tags()));
    }

    @Override
    protected List<String> tagsOf(ContractEventDataDto data) {
        return data.tags();
    }
}
