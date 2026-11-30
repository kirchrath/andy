package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.converter.AppointmentElementConverter;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.AppointmentElement;
import de.kirchrath.andy.core.data.repository.AppointmentElementRepository;
import de.kirchrath.andy.core.dto.AppointmentEventDataDto;
import de.kirchrath.andy.core.dto.AppointmentEventDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.Validator;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AppointmentElementProcessor extends ElementProcessor<AppointmentEventDataDto, AppointmentElement, AppointmentEventDto> {

    private final AppointmentElementRepository appointmentElementRepository;
    private final AppointmentElementConverter appointmentElementConverter;

    public AppointmentElementProcessor(
            TopicProperties topicProperties,
            PromptProperties promptProperties,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags,
            AppointmentElementRepository appointmentElementRepository,
            AppointmentElementConverter appointmentElementConverter) {
        super(AndyElementType.APPOINTMENT, topicProperties.appointment(), promptProperties.appointment(), new ParameterizedTypeReference<>() {
        }, elementQualificationClient, elementEventPublisher, validator, elementTags);
        this.appointmentElementRepository = appointmentElementRepository;
        this.appointmentElementConverter = appointmentElementConverter;
    }

    @Override
    protected AppointmentElement toEntity(UUID outboundEventId, AppointmentEventDataDto data) {
        return appointmentElementConverter.toEntity(outboundEventId, data);
    }

    @Override
    protected AppointmentElement save(AppointmentElement element) {
        return appointmentElementRepository.save(element);
    }

    @Override
    protected AppointmentEventDto toEventDto(OutboundEvent outboundEvent, AppointmentElement element) {
        return appointmentElementConverter.toEventDto(outboundEvent, element);
    }

    @Override
    protected AppointmentEventDataDto withNormalizedTags(AppointmentEventDataDto data) {
        return new AppointmentEventDataDto(data.title(), data.start(), data.end(), data.allDay(), data.location(),
                data.description(), elementTags().normalize(data.tags()));
    }

    @Override
    protected List<String> tagsOf(AppointmentEventDataDto data) {
        return data.tags();
    }
}
