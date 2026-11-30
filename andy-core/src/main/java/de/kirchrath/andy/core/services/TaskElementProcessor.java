package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.converter.TaskElementConverter;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.TaskElement;
import de.kirchrath.andy.core.data.repository.TaskElementRepository;
import de.kirchrath.andy.core.dto.TaskEventDataDto;
import de.kirchrath.andy.core.dto.TaskEventDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.Validator;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TaskElementProcessor extends ElementProcessor<TaskEventDataDto, TaskElement, TaskEventDto> {

    private final TaskElementRepository taskElementRepository;
    private final TaskElementConverter taskElementConverter;

    public TaskElementProcessor(
            TopicProperties topicProperties,
            PromptProperties promptProperties,
            ElementQualificationClient elementQualificationClient,
            ElementEventPublisher elementEventPublisher,
            Validator validator,
            ElementTags elementTags,
            TaskElementRepository taskElementRepository,
            TaskElementConverter taskElementConverter) {
        super(AndyElementType.TASK, topicProperties.task(), promptProperties.task(), new ParameterizedTypeReference<>() {
        }, elementQualificationClient, elementEventPublisher, validator, elementTags);
        this.taskElementRepository = taskElementRepository;
        this.taskElementConverter = taskElementConverter;
    }

    @Override
    protected TaskElement toEntity(UUID outboundEventId, TaskEventDataDto data) {
        return taskElementConverter.toEntity(outboundEventId, data);
    }

    @Override
    protected TaskElement save(TaskElement element) {
        return taskElementRepository.save(element);
    }

    @Override
    protected TaskEventDto toEventDto(OutboundEvent outboundEvent, TaskElement element) {
        return taskElementConverter.toEventDto(outboundEvent, element);
    }

    @Override
    protected TaskEventDataDto withNormalizedTags(TaskEventDataDto data) {
        return new TaskEventDataDto(data.title(), data.description(), data.dueDate(), data.priority(),
                elementTags().normalize(data.tags()));
    }

    @Override
    protected List<String> tagsOf(TaskEventDataDto data) {
        return data.tags();
    }
}
