package de.kirchrath.andy.core.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.data.entity.EntityWithId;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.dto.ElementEventDto;
import de.kirchrath.andy.core.dto.QualificationResultDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

@Transactional(propagation = Propagation.MANDATORY)
public abstract class ElementProcessor<D, E extends EntityWithId<E>, V extends ElementEventDto> {

    private final AndyElementType type;
    private final String topic;
    private final Resource prompt;
    private final ParameterizedTypeReference<QualificationResultDto<D>> resultType;
    private final ElementQualificationClient elementQualificationClient;
    private final ElementEventPublisher elementEventPublisher;
    private final Validator validator;
    private final ElementTags elementTags;

    protected ElementProcessor(
            AndyElementType type,
            String topic,
            Resource prompt,
            ParameterizedTypeReference<QualificationResultDto<D>> resultType,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags) {
        this.type = type;
        this.topic = topic;
        this.prompt = prompt;
        this.resultType = resultType;
        this.elementQualificationClient = elementQualificationClient;
        this.elementEventPublisher = elementEventPublisher;
        this.validator = validator;
        this.elementTags = elementTags;
    }

    @Transactional(propagation = Propagation.SUPPORTS)
    public AndyElementType type() {
        return type;
    }

    /** The elements of this type in the input; none if the AI found none (the caller decides whether that is an error). */
    public List<D> qualify(LifeArea area, String text, OffsetDateTime referenceTime) {
        var result = elementQualificationClient.qualify(
                area, prompt, text, referenceTime, elementTags.known(area), resultType);
        if (result == null || result.items() == null || result.items().isEmpty()) {
            return List.of();
        }
        var items = result.items().stream().map(this::withNormalizedTags).toList();
        items.forEach(this::validate);
        return items;
    }

    public void storeAndPublish(OutboundEvent outboundEvent, D data) {
        var element = save(toEntity(outboundEvent.id(), data));
        elementTags.learn(outboundEvent.area(), tagsOf(data));
        elementEventPublisher.publish(topic, toEventDto(outboundEvent, element));
    }

    /** The data with its tags normalized by {@link ElementTags#normalize}; element types without tags keep it as is. */
    protected D withNormalizedTags(D data) {
        return data;
    }

    protected List<String> tagsOf(D data) {
        return List.of();
    }

    protected abstract E toEntity(UUID outboundEventId, D data);

    protected abstract E save(E element);

    protected abstract V toEventDto(OutboundEvent outboundEvent, E element);

    protected ElementTags elementTags() {
        return elementTags;
    }

    private void validate(D data) {
        var violations = validator.validate(data);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }
}
