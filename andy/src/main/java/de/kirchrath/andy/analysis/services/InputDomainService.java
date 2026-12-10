package de.kirchrath.andy.analysis.services;

import de.kirchrath.andy.analysis.data.repository.InputElementRepository;
import de.kirchrath.andy.analysis.data.entity.InputElement;
import java.util.stream.Collectors;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.converter.InputMapper;
import de.kirchrath.andy.analysis.data.entity.Input;
import de.kirchrath.andy.analysis.data.entity.InputStatus;
import de.kirchrath.andy.analysis.data.repository.InputRepository;
import de.kirchrath.andy.analysis.dto.InputCreateDto;
import de.kirchrath.andy.analysis.dto.InputListDto;
import de.kirchrath.andy.analysis.exception.InputNotFailedException;
import de.kirchrath.andy.analysis.exception.InputNotFoundException;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.source.api.SourceInputEventDto;
import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.platform.api.ProjectLookup;
import de.kirchrath.andy.platform.api.ProjectUnavailableException;

/** The inputs of the members of the tenant of the context. */
@Service
@Transactional
public class InputDomainService {

    /** The newest first. */
    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("createdDate"), Sort.Order.asc("id"));

    private final InputRepository repository;
    private final InputElementRepository elementRepository;
    private final InputMapper mapper;
    private final ProjectLookup projectLookup;
    private final ApplicationEventPublisher eventPublisher;
    private final TimeProvider timeProvider;
    private final CurrentUser currentUser;

    public InputDomainService(InputRepository repository, InputElementRepository elementRepository, InputMapper mapper, ProjectLookup projectLookup,
            ApplicationEventPublisher eventPublisher,
            TimeProvider timeProvider, CurrentUser currentUser) {
        this.repository = repository;
        this.elementRepository = elementRepository;
        this.mapper = mapper;
        this.projectLookup = projectLookup;
        this.eventPublisher = eventPublisher;
        this.timeProvider = timeProvider;
        this.currentUser = currentUser;
    }

    public ResourceReferenceDto create(InputCreateDto create) {
        if (create.projectId() != null && !projectLookup.isActive(create.projectId())) {
            throw new ProjectUnavailableException(create.projectId());
        }
        var input = repository.save(Input.builder()
                .projectId(create.projectId())
                .triggeredBy(currentUser.id().orElse(null))
                .text(create.text().strip())
                .status(InputStatus.RECEIVED)
                .nextAttemptAt(timeProvider.now())
                .build());
        eventPublisher.publishEvent(new InputChangedEvent(input.id()));
        return new ResourceReferenceDto(input.id());
    }

    /** An entry a source read; one that is already known (a delivery repeated, a mailbox read again) is ignored. */
    public void createFromSource(SourceInputEventDto event) {
        if (repository.existsById(event.id()) || repository.existsBySourceIdAndExternalId(event.sourceId(), event.externalId())) {
            return;
        }
        var input = repository.save(Input.builder()
                .id(event.id())
                .sourceId(event.sourceId())
                .externalId(event.externalId())
                .originFrom(event.from())
                .originSubject(event.subject())
                .triggeredBy(event.triggeredBy())
                .text(event.text().strip())
                .status(InputStatus.RECEIVED)
                .nextAttemptAt(timeProvider.now())
                .build());
        eventPublisher.publishEvent(new InputChangedEvent(input.id()));
    }

    @Transactional(readOnly = true)
    public InputListDto list(Pageable pageable) {
        var inputs = repository.findAll(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER));
        var elements = elementRepository.findByInputIdInOrderByPosition(inputs.getContent().stream().map(Input::id).toList()).stream()
                .collect(Collectors.groupingBy(InputElement::inputId));
        var items = inputs.getContent().stream()
                .map(input -> mapper.toListItemDto(input,
                        elements.getOrDefault(input.id(), List.of()).stream().map(mapper::toElementDto).toList()))
                .toList();
        return new InputListDto(items, inputs.getTotalPages(), inputs.getTotalElements());
    }

    /** A failed input gets a fresh chance, e.g. after the AI setting was corrected. */
    public void retry(UUID id) {
        var input = repository.findById(id).orElseThrow(() -> new InputNotFoundException(id));
        if (input.status() != InputStatus.FAILED) {
            throw new InputNotFailedException(id);
        }
        repository.save(input.toBuilder()
                .status(InputStatus.RECEIVED)
                .attempts(0)
                .failure(null)
                .nextAttemptAt(timeProvider.now())
                .build());
        eventPublisher.publishEvent(new InputChangedEvent(id));
    }
}
