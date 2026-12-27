package de.kirchrath.andy.analysis.services;

import de.kirchrath.andy.analysis.dto.InputElementDto;
import de.kirchrath.andy.analysis.data.repository.InputElementRepository;
import de.kirchrath.andy.analysis.data.entity.InputElement;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.time.Duration;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.config.AnalysisProperties;
import de.kirchrath.andy.analysis.data.entity.Input;
import de.kirchrath.andy.analysis.data.entity.InputStatus;
import de.kirchrath.andy.analysis.data.entity.ElementType;
import de.kirchrath.andy.analysis.data.repository.AiSettingRepository;
import de.kirchrath.andy.analysis.data.repository.DisabledElementTypeRepository;
import de.kirchrath.andy.analysis.data.repository.InputRepository;
import de.kirchrath.andy.analysis.dto.AiProviderTypeDto;
import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;
import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.platform.api.KnownTags;
import de.kirchrath.andy.platform.api.ProjectLookup;
import java.util.List;

/**
 * The life of an input in the analysis of the tenant of the context: the planner queues it, a worker begins, completes or
 * fails it. The AI is called by the worker between {@code begin} and {@code complete}/{@code fail}, outside of any transaction.
 */
@Service
@Transactional
public class InputAnalysisDomainService {

    private static de.kirchrath.andy.platform.api.ElementOriginDto originOf(Input input) {
        return input.sourceId() == null ? null
                : new de.kirchrath.andy.platform.api.ElementOriginDto(input.sourceId(), input.originFrom(), input.originSubject());
    }

    private static final Logger LOG = LoggerFactory.getLogger(InputAnalysisDomainService.class);
    private static final int MAX_FAILURE_LENGTH = 500;
    private static final Sort OLDEST_FIRST = Sort.by(Sort.Order.asc("createdDate"), Sort.Order.asc("id"));

    private final InputRepository inputRepository;
    private final InputElementRepository inputElementRepository;
    private final AiSettingRepository aiSettingRepository;
    private final DisabledElementTypeRepository disabledElementTypeRepository;
    private final TenantEncryption encryption;
    private final KnownTags knownTags;
    private final ProjectLookup projectLookup;
    private final BaseUrlPolicy baseUrlPolicy;
    private final AnalysisProperties properties;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public InputAnalysisDomainService(InputRepository inputRepository, InputElementRepository inputElementRepository, AiSettingRepository aiSettingRepository,
            DisabledElementTypeRepository disabledElementTypeRepository, TenantEncryption encryption, KnownTags knownTags, ProjectLookup projectLookup, BaseUrlPolicy baseUrlPolicy, AnalysisProperties properties,
            TimeProvider timeProvider, ApplicationEventPublisher eventPublisher) {
        this.inputRepository = inputRepository;
        this.inputElementRepository = inputElementRepository;
        this.aiSettingRepository = aiSettingRepository;
        this.disabledElementTypeRepository = disabledElementTypeRepository;
        this.encryption = encryption;
        this.knownTags = knownTags;
        this.projectLookup = projectLookup;
        this.baseUrlPolicy = baseUrlPolicy;
        this.properties = properties;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Gives inputs that are due to the workers, as many as the tenant may have in analysis; takes back the jobs whose lease
     * has ended. A tenant without AI setting or without an active element type is skipped, its inputs wait.
     */
    public void plan() {
        if (aiSettingRepository.findSetting().isEmpty() || activeTypes().isEmpty()) {
            return;
        }
        var now = timeProvider.now();
        inputRepository.findByStatusAndQueuedAtBefore(InputStatus.QUEUED, now.minus(properties.lease()))
                .forEach(input -> fail(input, "No result within " + properties.lease().toMinutes() + " minutes"));
        var free = properties.maxQueued() - inputRepository.countByStatus(InputStatus.QUEUED);
        if (free <= 0) {
            return;
        }
        for (var input : inputRepository.findByStatusAndNextAttemptAtLessThanEqual(InputStatus.RECEIVED, now,
                OLDEST_FIRST, Limit.of((int) free))) {
            var queued = inputRepository.save(input.toBuilder().status(InputStatus.QUEUED).queuedAt(now).build());
            eventPublisher.publishEvent(new InputQueuedEvent(queued.id()));
            eventPublisher.publishEvent(new InputChangedEvent(queued.id()));
        }
    }

    /**
     * The request for a worker, or {@code null} if there is nothing to do: the input is not queued (a job delivered twice or
     * an input already finished), the AI setting cannot be used any more (which fails the input) or every element type was
     * switched off in the meantime (the input waits again, without a failed attempt).
     */
    public AnalysisRequestDto begin(UUID id) {
        var input = inputRepository.findById(id).filter(found -> found.status() == InputStatus.QUEUED).orElse(null);
        if (input == null) {
            return null;
        }
        var setting = aiSettingRepository.findSetting().orElse(null);
        if (setting == null) {
            fail(input, "The tenant has no AI setting");
            return null;
        }
        var types = activeTypes();
        if (types.isEmpty()) {
            inputRepository.save(input.toBuilder().status(InputStatus.RECEIVED).queuedAt(null).build());
            eventPublisher.publishEvent(new InputChangedEvent(id));
            return null;
        }
        try {
            baseUrlPolicy.check(setting.type(), setting.baseUrl());
            var apiKey = setting.apiKey() == null ? null : encryption.decrypt(setting.apiKey());
            return new AnalysisRequestDto(id, input.text(), AiProviderTypeDto.valueOf(setting.type().name()),
                    setting.baseUrl(), setting.model(), apiKey, types, knownTags.newest(), input.projectId(),
                    input.projectId() == null ? projectLookup.options() : List.of(), originOf(input), input.triggeredBy());
        } catch (RuntimeException e) {
            fail(input, String.valueOf(e.getMessage()));
            return null;
        }
    }

    /** Completes the analysis and keeps the elements it found; those of an earlier analysis of the input are replaced. */
    public void complete(UUID id, List<InputElementDto> elements) {
        inputRepository.findById(id).filter(input -> input.status() == InputStatus.QUEUED).ifPresent(input -> {
            inputElementRepository.deleteByInputId(id);
            inputElementRepository.saveAll(IntStream.range(0, elements.size())
                    .mapToObj(position -> InputElement.builder().id(elements.get(position).id()).inputId(id)
                            .type(ElementType.valueOf(elements.get(position).type().name())).title(elements.get(position).title())
                            .position(position).build())
                    .toList());
            inputRepository.save(input.toBuilder().status(InputStatus.ANALYZED).queuedAt(null).failure(null).waitingForAi(false).aiAddressUnknown(false).build());
            eventPublisher.publishEvent(new InputChangedEvent(id));
        });
    }

    /**
     * The AI provider cannot be reached: the input waits without a failed attempt. So do all other inputs that are due before
     * the next try, otherwise every one of them would find out by itself.
     *
     * @param aiAddressUnknown nobody knows the address of the provider, which the member should see: it may be mistyped
     */
    public void postpone(UUID id, boolean aiAddressUnknown) {
        inputRepository.findById(id).filter(input -> input.status() == InputStatus.QUEUED).ifPresent(input -> {
            var nextTry = timeProvider.now().plus(properties.unreachableInterval());
            var others = inputRepository.findByStatusAndNextAttemptAtLessThanEqual(InputStatus.RECEIVED, nextTry, OLDEST_FIRST,
                    Limit.unlimited());
            Stream.concat(Stream.of(input), others.stream()).forEach(waiting -> {
                inputRepository.save(waiting.toBuilder().status(InputStatus.RECEIVED).queuedAt(null).nextAttemptAt(nextTry)
                        .waitingForAi(true).aiAddressUnknown(aiAddressUnknown).build());
                if (!waiting.waitingForAi() || waiting.aiAddressUnknown() != aiAddressUnknown || waiting.status() == InputStatus.QUEUED) {
                    eventPublisher.publishEvent(new InputChangedEvent(waiting.id()));
                }
            });
        });
    }

    public void fail(UUID id, String reason) {
        inputRepository.findById(id).filter(input -> input.status() == InputStatus.QUEUED)
                .ifPresent(input -> fail(input, reason));
    }

    private void fail(Input input, String reason) {
        var attempts = input.attempts() + 1;
        var failure = reason.length() > MAX_FAILURE_LENGTH ? reason.substring(0, MAX_FAILURE_LENGTH) : reason;
        var next = input.toBuilder().attempts(attempts).queuedAt(null).failure(failure).waitingForAi(false).aiAddressUnknown(false);
        if (attempts >= properties.maxAttempts()) {
            next.status(InputStatus.FAILED);
            LOG.warn("Analysis of input {} failed {} times, giving up: {}", input.id(), attempts, failure);
        } else {
            next.status(InputStatus.RECEIVED).nextAttemptAt(timeProvider.now().plus(backoff(attempts)));
        }
        inputRepository.save(next.build());
        eventPublisher.publishEvent(new InputChangedEvent(input.id()));
    }

    private Set<ElementTypeDto> activeTypes() {
        var active = EnumSet.allOf(ElementType.class);
        disabledElementTypeRepository.findAll().forEach(disabled -> active.remove(disabled.type()));
        return active.stream().map(type -> ElementTypeDto.valueOf(type.name()))
                .collect(java.util.stream.Collectors.toCollection(() -> EnumSet.noneOf(ElementTypeDto.class)));
    }

    /** One base interval after the first failure, doubled with every further one, at most the maximum. */
    private Duration backoff(int attempts) {
        var factor = 1L << Math.min(attempts - 1, 20);
        var delay = properties.backoffBase().multipliedBy(factor);
        return delay.compareTo(properties.backoffMax()) > 0 ? properties.backoffMax() : delay;
    }
}
