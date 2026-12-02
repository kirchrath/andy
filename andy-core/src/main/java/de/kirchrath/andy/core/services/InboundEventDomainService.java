package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.converter.InboundEventConverter;
import de.kirchrath.andy.core.converter.LifeAreaConverter;
import de.kirchrath.andy.core.data.entity.EventData;
import de.kirchrath.andy.core.data.entity.EventSource;
import de.kirchrath.andy.core.data.entity.InboundEvent;
import de.kirchrath.andy.core.data.entity.InboundEventStatus;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.repository.InboundEventRepository;
import de.kirchrath.andy.core.data.repository.OutboundEventRepository;
import de.kirchrath.andy.core.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.core.data.entity.ProjectStatus;
import de.kirchrath.andy.core.exception.InboundEventNotFailedException;
import de.kirchrath.andy.core.exception.InboundEventNotFoundException;
import de.kirchrath.andy.core.exception.ProjectNotAllowedException;
import de.kirchrath.andy.core.dto.InboundEventListDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.ManualInputDataDto;
import de.kirchrath.andy.core.dto.ResourceReferenceDto;
import de.kirchrath.andy.core.dto.mail.EmailEventDto;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Service
@Transactional
public class InboundEventDomainService {

    private final InboundEventRepository inboundEventRepository;
    private final OutboundEventRepository outboundEventRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final InboundEventConverter inboundEventConverter;
    private final InboundEventReader inboundEventReader;
    private final LifeAreaConverter lifeAreaConverter;
    private final JsonMapper jsonMapper;
    private final ApplicationEventPublisher eventPublisher;

    public InboundEventDomainService(
            InboundEventRepository inboundEventRepository,
            OutboundEventRepository outboundEventRepository,
            ProjectProjectionRepository projectProjectionRepository,
            InboundEventConverter inboundEventConverter,
            InboundEventReader inboundEventReader,
            LifeAreaConverter lifeAreaConverter,
            JsonMapper jsonMapper,
            ApplicationEventPublisher eventPublisher) {
        this.inboundEventRepository = inboundEventRepository;
        this.outboundEventRepository = outboundEventRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.inboundEventConverter = inboundEventConverter;
        this.inboundEventReader = inboundEventReader;
        this.lifeAreaConverter = lifeAreaConverter;
        this.jsonMapper = jsonMapper;
        this.eventPublisher = eventPublisher;
    }

    public ResourceReferenceDto createManualInboundEvent(ManualInputDataDto input) {
        var area = lifeAreaConverter.toEntity(input.area());
        if (input.projectId() != null) {
            // An unknown project is accepted: andy-project may not have reported it yet; classification checks again.
            projectProjectionRepository.findByProjectId(input.projectId())
                    .filter(project -> project.area() != area || project.status() != ProjectStatus.ACTIVE)
                    .ifPresent(project -> {
                        throw new ProjectNotAllowedException(input.projectId());
                    });
        }
        return new ResourceReferenceDto(inboundEventRepository
                .save(received(EventSource.MANUAL, null, input.projectId(), area, input))
                .id());
    }

    /** Stores a fetched email once; the same email again (e.g. after a retry) is ignored. */
    public void createMailInboundEvent(EmailEventDto email) {
        if (inboundEventRepository.existsBySourceAndSourceId(EventSource.MAIL, email.getId())) {
            log.debug("Email {} is already known", email.getId());
            return;
        }
        var data = email.getData();
        var inboundEvent = inboundEventRepository.save(
                received(EventSource.MAIL, email.getId(), null, lifeAreaConverter.toEntity(data.getArea()), data));
        eventPublisher.publishEvent(new InboundEventStatusChangedEvent(inboundEvent.id()));
    }

    /** Queues an input whose analysis failed for the analysis again, with fresh attempts. */
    public void retryInboundEvent(UUID inboundEventId) {
        var inboundEvent = inboundEventRepository.findById(inboundEventId)
                .orElseThrow(() -> new InboundEventNotFoundException(inboundEventId));
        if (inboundEvent.status() != InboundEventStatus.FAILED) {
            throw new InboundEventNotFailedException(inboundEventId);
        }
        inboundEventRepository.save(inboundEvent.withStatus(InboundEventStatus.RECEIVED).withAttempts(0));
        eventPublisher.publishEvent(new InboundEventStatusChangedEvent(inboundEventId));
    }

    @Transactional(readOnly = true)
    /** @param areas only the inbound events of these life areas, all without any */
    public InboundEventListDto listInboundEvents(List<LifeAreaDto> areas, Pageable pageable) {
        var page = PageRequest.of(
                pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Order.desc(InboundEvent::createdDate)));
        var inboundEvents = inboundEventRepository.findByAreaIn(lifeAreaConverter.toAreas(areas), page);
        var outboundEvents = outboundEventRepository
                .findByInboundEventIdIn(inboundEvents.map(InboundEvent::id).getContent())
                .stream()
                .collect(Collectors.groupingBy(OutboundEvent::inboundEventId));
        var items = inboundEvents
                .map(inboundEvent -> inboundEventConverter.toListItemDto(
                        inboundEvent,
                        inboundEventReader.manualInput(inboundEvent),
                        inboundEventReader.email(inboundEvent),
                        outboundEvents.getOrDefault(inboundEvent.id(), List.<OutboundEvent>of())))
                .getContent();
        return new InboundEventListDto(items, inboundEvents.getTotalPages(), inboundEvents.getTotalElements());
    }

    private InboundEvent received(EventSource source, UUID sourceId, UUID projectId, LifeArea area, Object data) {
        return new InboundEvent(
                null,
                source,
                sourceId,
                area,
                projectId,
                new EventData(jsonMapper.writeValueAsString(data)),
                InboundEventStatus.RECEIVED,
                0,
                null,
                null,
                null);
    }
}
