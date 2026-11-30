package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.converter.NoteElementConverter;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.NoteElement;
import de.kirchrath.andy.core.data.repository.NoteElementRepository;
import de.kirchrath.andy.core.dto.NoteEventDataDto;
import de.kirchrath.andy.core.dto.NoteEventDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.Validator;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class NoteElementProcessor extends ElementProcessor<NoteEventDataDto, NoteElement, NoteEventDto> {

    private final NoteElementRepository noteElementRepository;
    private final NoteElementConverter noteElementConverter;

    public NoteElementProcessor(
            TopicProperties topicProperties,
            PromptProperties promptProperties,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags,
            NoteElementRepository noteElementRepository,
            NoteElementConverter noteElementConverter) {
        super(AndyElementType.NOTE, topicProperties.note(), promptProperties.note(), new ParameterizedTypeReference<>() {
        }, elementQualificationClient, elementEventPublisher, validator, elementTags);
        this.noteElementRepository = noteElementRepository;
        this.noteElementConverter = noteElementConverter;
    }

    @Override
    protected NoteElement toEntity(UUID outboundEventId, NoteEventDataDto data) {
        return noteElementConverter.toEntity(outboundEventId, data);
    }

    @Override
    protected NoteElement save(NoteElement element) {
        return noteElementRepository.save(element);
    }

    @Override
    protected NoteEventDto toEventDto(OutboundEvent outboundEvent, NoteElement element) {
        return noteElementConverter.toEventDto(outboundEvent, element);
    }

    @Override
    protected NoteEventDataDto withNormalizedTags(NoteEventDataDto data) {
        return new NoteEventDataDto(data.title(), data.summary(), elementTags().normalize(data.tags()));
    }

    @Override
    protected List<String> tagsOf(NoteEventDataDto data) {
        return data.tags();
    }
}
