package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.converter.ShoppingItemElementConverter;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.ShoppingItemElement;
import de.kirchrath.andy.core.data.repository.ShoppingItemElementRepository;
import de.kirchrath.andy.core.dto.ShoppingItemEventDataDto;
import de.kirchrath.andy.core.dto.ShoppingItemEventDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.Validator;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ShoppingItemElementProcessor extends ElementProcessor<ShoppingItemEventDataDto, ShoppingItemElement, ShoppingItemEventDto> {

    private final ShoppingItemElementRepository shoppingItemElementRepository;
    private final ShoppingItemElementConverter shoppingItemElementConverter;

    public ShoppingItemElementProcessor(
            TopicProperties topicProperties,
            PromptProperties promptProperties,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags,
            ShoppingItemElementRepository shoppingItemElementRepository,
            ShoppingItemElementConverter shoppingItemElementConverter) {
        super(AndyElementType.SHOPPING_ITEM, topicProperties.shoppingItem(), promptProperties.shoppingItem(), new ParameterizedTypeReference<>() {
        }, elementQualificationClient, elementEventPublisher, validator, elementTags);
        this.shoppingItemElementRepository = shoppingItemElementRepository;
        this.shoppingItemElementConverter = shoppingItemElementConverter;
    }

    @Override
    protected ShoppingItemElement toEntity(UUID outboundEventId, ShoppingItemEventDataDto data) {
        return shoppingItemElementConverter.toEntity(outboundEventId, data);
    }

    @Override
    protected ShoppingItemElement save(ShoppingItemElement element) {
        return shoppingItemElementRepository.save(element);
    }

    @Override
    protected ShoppingItemEventDto toEventDto(OutboundEvent outboundEvent, ShoppingItemElement element) {
        return shoppingItemElementConverter.toEventDto(outboundEvent, element);
    }
}
