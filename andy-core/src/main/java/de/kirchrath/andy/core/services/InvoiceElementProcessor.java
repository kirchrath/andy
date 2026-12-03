package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.converter.InvoiceElementConverter;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.InvoiceElement;
import de.kirchrath.andy.core.data.repository.InvoiceElementRepository;
import de.kirchrath.andy.core.dto.InvoiceEventDataDto;
import de.kirchrath.andy.core.dto.InvoiceEventDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.Validator;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class InvoiceElementProcessor extends ElementProcessor<InvoiceEventDataDto, InvoiceElement, InvoiceEventDto> {

    private final InvoiceElementRepository invoiceElementRepository;
    private final InvoiceElementConverter invoiceElementConverter;

    public InvoiceElementProcessor(
            TopicProperties topicProperties,
            PromptProperties promptProperties,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags,
            InvoiceElementRepository invoiceElementRepository,
            InvoiceElementConverter invoiceElementConverter) {
        super(AndyElementType.INVOICE, topicProperties.invoice(), promptProperties.invoice(), new ParameterizedTypeReference<>() {
        }, elementQualificationClient, elementEventPublisher, validator, elementTags);
        this.invoiceElementRepository = invoiceElementRepository;
        this.invoiceElementConverter = invoiceElementConverter;
    }

    @Override
    protected InvoiceElement toEntity(UUID outboundEventId, InvoiceEventDataDto data) {
        return invoiceElementConverter.toEntity(outboundEventId, data);
    }

    @Override
    protected InvoiceElement save(InvoiceElement element) {
        return invoiceElementRepository.save(element);
    }

    @Override
    protected InvoiceEventDto toEventDto(OutboundEvent outboundEvent, InvoiceElement element) {
        return invoiceElementConverter.toEventDto(outboundEvent, element);
    }

    @Override
    protected InvoiceEventDataDto withNormalizedTags(InvoiceEventDataDto data) {
        return new InvoiceEventDataDto(data.issuer(), data.invoiceNumber(), data.amount(), data.currency(), data.dueDate(),
                data.description(), elementTags().normalize(data.tags()));
    }

    @Override
    protected List<String> tagsOf(InvoiceEventDataDto data) {
        return data.tags();
    }
}
