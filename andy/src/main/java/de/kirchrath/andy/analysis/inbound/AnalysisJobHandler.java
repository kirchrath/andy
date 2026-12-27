package de.kirchrath.andy.analysis.inbound;

import de.kirchrath.andy.analysis.dto.InputElementDto;
import java.util.ArrayList;
import java.util.stream.IntStream;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.dto.AnalysisJobDto;
import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.outbound.AiReachability;
import de.kirchrath.andy.analysis.outbound.AnalysisElementPublisher;
import de.kirchrath.andy.analysis.outbound.ElementExtractor;
import de.kirchrath.andy.analysis.outbound.PageReader;
import de.kirchrath.andy.analysis.outbound.Reachability;
import de.kirchrath.andy.analysis.services.InputAnalysisApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.platform.api.TimeProvider;
import java.util.UUID;
import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;

/**
 * The worker: analyzes the input of a job, asking the AI once per active element type. The AI is called outside of any transaction, so no connection waits for it. A failed
 * analysis is not an error of the handler (that would retry it at once), it is noted at the input and tried again later. If the AI provider cannot be reached,
 * the input waits for it without a failed attempt; this is also checked after a failure, as the provider may vanish in between.
 */
@Component
public class AnalysisJobHandler {

    private final InputAnalysisApplicationService applicationService;
    private final ElementExtractor extractor;
    private final AnalysisElementPublisher publisher;
    private final TimeProvider timeProvider;
    private final PageReader pageReader;
    private final AiReachability reachability;

    public AnalysisJobHandler(InputAnalysisApplicationService applicationService, ElementExtractor extractor,
            AnalysisElementPublisher publisher, TimeProvider timeProvider, PageReader pageReader,
            AiReachability reachability) {
        this.reachability = reachability;
        this.pageReader = pageReader;
        this.applicationService = applicationService;
        this.extractor = extractor;
        this.publisher = publisher;
        this.timeProvider = timeProvider;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-job}",
            retryTopic = "${app.kafka.topics.analysis-job-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-job}")
    public void handle(AnalysisJobDto job) {
        var begun = applicationService.begin(job.id());
        if (begun == null) {
            return;
        }
        var before = reachability.check(begun.type(), begun.baseUrl());
        if (before != Reachability.REACHABLE) {
            applicationService.postpone(job.id(), before == Reachability.ADDRESS_UNKNOWN);
            return;
        }
        var found = new ArrayList<InputElementDto>();
        try {
            var request = withPage(begun);
            var now = timeProvider.now();
            var projectId = projectOf(job, request);
            if (request.types().contains(ElementTypeDto.TASK)) {
                var tasks = extractor.extractTasks(request, now);
                IntStream.range(0, tasks.size())
                        .forEach(position -> found.add(publisher.publishTask(job.id(), projectId, request.origin(), request.triggeredBy(), position, tasks.get(position))));
            }
            if (request.types().contains(ElementTypeDto.APPOINTMENT)) {
                var appointments = extractor.extractAppointments(request, now);
                IntStream.range(0, appointments.size())
                        .forEach(position -> found.add(publisher.publishAppointment(job.id(), projectId, request.origin(), request.triggeredBy(), position, appointments.get(position))));
            }
            if (request.types().contains(ElementTypeDto.NOTE)) {
                var notes = extractor.extractNotes(request, now);
                IntStream.range(0, notes.size())
                        .forEach(position -> found.add(publisher.publishNote(job.id(), projectId, request.origin(), request.triggeredBy(), position, notes.get(position))));
            }
            if (request.types().contains(ElementTypeDto.SHOPPING)) {
                var items = extractor.extractShopping(request, now);
                IntStream.range(0, items.size())
                        .forEach(position -> found.add(publisher.publishShopping(job.id(), request.triggeredBy(), position, items.get(position))));
            }
            if (request.types().contains(ElementTypeDto.CONTRACT)) {
                var contracts = extractor.extractContracts(request, now);
                IntStream.range(0, contracts.size())
                        .forEach(position -> found.add(publisher.publishContract(job.id(), request.triggeredBy(), position, contracts.get(position))));
            }
            if (request.types().contains(ElementTypeDto.INVOICE)) {
                var invoices = extractor.extractInvoices(request, now);
                IntStream.range(0, invoices.size())
                        .forEach(position -> found.add(publisher.publishInvoice(job.id(), request.triggeredBy(), position, invoices.get(position))));
            }
        } catch (RuntimeException e) {
            var after = reachability.check(begun.type(), begun.baseUrl());
            if (after == Reachability.REACHABLE) {
                applicationService.fail(job.id(), String.valueOf(e.getMessage()));
            } else {
                applicationService.postpone(job.id(), after == Reachability.ADDRESS_UNKNOWN);
            }
            return;
        }
        applicationService.complete(job.id(), found);
    }

    /** An input that is nothing but a link is analyzed with the text of its page, which is read here, outside of any transaction. */
    private AnalysisRequestDto withPage(AnalysisRequestDto request) {
        var link = PageReader.linkOf(request.text());
        if (link.isEmpty()) {
            return request;
        }
        var text = link.get() + "\n\n" + pageReader.read(link.get());
        return new AnalysisRequestDto(request.inputId(), text, request.type(), request.baseUrl(), request.model(), request.apiKey(),
                request.types(), request.knownTags(), request.projectId(), request.projects(), request.origin(), request.triggeredBy());
    }

    /** The project the member chose; otherwise the one the AI picks among the existing ones or proposes anew. */
    private UUID projectOf(AnalysisJobDto job, AnalysisRequestDto request) {
        if (request.projectId() != null) {
            return request.projectId();
        }
        var decision = extractor.decideProject(request);
        if (decision == null) {
            return null;
        }
        var chosen = request.projects().stream()
                .filter(project -> project.id().toString().equals(decision.projectId()))
                .findFirst();
        if (chosen.isPresent()) {
            return chosen.get().id();
        }
        var proposal = decision.proposal();
        if (proposal == null || proposal.name() == null || proposal.name().isBlank()) {
            return null;
        }
        var taken = request.projects().stream()
                .filter(project -> project.name().strip().equalsIgnoreCase(proposal.name().strip()))
                .findFirst();
        return taken.isPresent() ? taken.get().id() : publisher.publishProject(job.id(), proposal);
    }
}
