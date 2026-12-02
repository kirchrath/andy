package de.kirchrath.andy.core.services;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.ai.AiProviders;
import de.kirchrath.andy.core.config.ClassificationProperties;
import de.kirchrath.andy.core.converter.AndyElementTypeConverter;
import de.kirchrath.andy.core.data.entity.InboundEvent;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.InboundEventStatus;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.OutboundEventStatus;
import de.kirchrath.andy.core.data.repository.InboundEventRepository;
import de.kirchrath.andy.core.data.repository.OutboundEventRepository;
import de.kirchrath.andy.core.exception.AiNotConfiguredException;
import de.kirchrath.andy.core.outbound.ElementClassificationClient;
import de.kirchrath.andy.core.outbound.ProjectProposalPublisher;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@Transactional
public class ClassificationDomainService {

    private final InboundEventRepository inboundEventRepository;
    private final OutboundEventRepository outboundEventRepository;
    private final ElementClassificationClient elementClassificationClient;
    private final Map<AndyElementType, ElementProcessor<?, ?, ?>> elementProcessors;
    private final AndyElementTypeConverter andyElementTypeConverter;
    private final InboundEventReader inboundEventReader;
    private final ClassificationProperties classificationProperties;
    private final ApplicationEventPublisher eventPublisher;
    private final ProjectAssigner projectAssigner;
    private final ProjectProposalPublisher projectProposalPublisher;
    private final AiProviders aiProviders;

    public ClassificationDomainService(
            InboundEventRepository inboundEventRepository,
            OutboundEventRepository outboundEventRepository,
            ElementClassificationClient elementClassificationClient,
            List<ElementProcessor<?, ?, ?>> elementProcessors,
            AndyElementTypeConverter andyElementTypeConverter,
            InboundEventReader inboundEventReader,
            ClassificationProperties classificationProperties,
            ApplicationEventPublisher eventPublisher,
            ProjectAssigner projectAssigner,
            ProjectProposalPublisher projectProposalPublisher,
            AiProviders aiProviders) {
        this.inboundEventRepository = inboundEventRepository;
        this.outboundEventRepository = outboundEventRepository;
        this.elementClassificationClient = elementClassificationClient;
        this.elementProcessors = new EnumMap<>(AndyElementType.class);
        elementProcessors.forEach(processor -> this.elementProcessors.put(processor.type(), processor));
        this.andyElementTypeConverter = andyElementTypeConverter;
        this.inboundEventReader = inboundEventReader;
        this.classificationProperties = classificationProperties;
        this.eventPublisher = eventPublisher;
        this.projectAssigner = projectAssigner;
        this.projectProposalPublisher = projectProposalPublisher;
        this.aiProviders = aiProviders;
    }

    public List<UUID> findInboundEventIdsToClassify() {
        // An area without AI provider waits (local edition); its inputs must not hold up those of the others.
        var areas = Arrays.stream(LifeArea.values()).filter(area -> aiProviders.isConfigured(area.name())).toList();
        if (areas.isEmpty()) {
            return List.of();
        }
        return inboundEventRepository.findByStatusAndAreaInOrderByCreatedDateAsc(
                        InboundEventStatus.RECEIVED, areas, Limit.of(classificationProperties.batchSize()))
                .stream()
                .map(InboundEvent::id)
                .toList();
    }

    public void classify(UUID inboundEventId) {
        var inboundEvent = inboundEventRepository.findById(inboundEventId).orElseThrow();
        List<QualifiedElement<?>> elements;
        ProjectAssignment assignment;
        try {
            var input = inboundEventReader.analysisInput(inboundEvent);
            var types = determineTypes(input);
            elements = types.stream()
                    .flatMap(type -> qualify(elementProcessors.get(type), input).stream())
                    .toList();
            // A type without result is skipped as long as another type has one; only an input without any result fails.
            if (elements.isEmpty() && !types.isEmpty()) {
                throw new IllegalStateException("No data could be extracted for the types " + types);
            }
            assignment = elements.isEmpty()
                    ? new ProjectAssignment(null, null)
                    : projectAssigner.assign(inboundEvent, input);
        } catch (AiNotConfiguredException e) {
            // Not an attempt: the input waits until the user has chosen an AI provider for its area.
            log.info("Inbound event {} waits: {}", inboundEvent.id(), e.getMessage());
            return;
        } catch (RuntimeException e) {
            recordFailedAttempt(inboundEvent, e);
            return;
        }
        if (assignment.proposal() != null) {
            projectProposalPublisher.publish(assignment.proposal());
        }
        var email = inboundEventReader.email(inboundEvent);
        elements.forEach(element -> element.storeAndPublish(outboundEventRepository.save(new OutboundEvent(
                null,
                inboundEvent.id(),
                element.type(),
                inboundEvent.area(),
                assignment.projectId(),
                inboundEvent.source(),
                email == null ? null : email.getFrom(),
                email == null ? null : email.getSubject(),
                OutboundEventStatus.PUBLISHED,
                null,
                null,
                null))));
        inboundEventRepository.save(inboundEvent.withStatus(InboundEventStatus.ANALYZED));
        eventPublisher.publishEvent(new InboundEventStatusChangedEvent(inboundEvent.id()));
        log.debug("Published {} element(s) for inbound event {}", elements.size(), inboundEvent.id());
    }

    private Set<AndyElementType> determineTypes(AnalysisInput input) {
        var result = elementClassificationClient.classify(input.area(), input.text(), input.typeHint());
        var types = new LinkedHashSet<AndyElementType>();
        if (input.typeHint() != null) {
            types.add(andyElementTypeConverter.toEntity(input.typeHint()));
        }
        if (result != null && result.types() != null) {
            result.types().forEach(type -> types.add(andyElementTypeConverter.toEntity(type)));
        }
        return types;
    }

    private <D> List<QualifiedElement<?>> qualify(ElementProcessor<D, ?, ?> processor, AnalysisInput input) {
        return processor.qualify(input.area(), input.text(), input.referenceTime()).stream()
                .<QualifiedElement<?>>map(data -> new QualifiedElement<>(processor, data))
                .toList();
    }

    private void recordFailedAttempt(InboundEvent inboundEvent, RuntimeException cause) {
        var attempts = inboundEvent.attempts() + 1;
        var maxAttempts = classificationProperties.maxAttempts();
        if (attempts >= maxAttempts) {
            log.error("Classification of inbound event {} failed finally after {} attempts",
                    inboundEvent.id(), attempts, cause);
            inboundEventRepository.save(inboundEvent.withAttempts(attempts).withStatus(InboundEventStatus.FAILED));
            eventPublisher.publishEvent(new InboundEventStatusChangedEvent(inboundEvent.id()));
        } else {
            log.warn("Classification of inbound event {} failed (attempt {}/{})",
                    inboundEvent.id(), attempts, maxAttempts, cause);
            inboundEventRepository.save(inboundEvent.withAttempts(attempts).withStatus(InboundEventStatus.RECEIVED));
        }
    }

    private record QualifiedElement<D>(ElementProcessor<D, ?, ?> processor, D data) {

        AndyElementType type() {
            return processor.type();
        }

        void storeAndPublish(OutboundEvent outboundEvent) {
            processor.storeAndPublish(outboundEvent, data);
        }
    }
}
