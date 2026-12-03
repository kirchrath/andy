package de.kirchrath.andy.invoice.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.invoice.converter.InvoiceConverter;
import de.kirchrath.andy.invoice.converter.ProjectProjectionConverter;
import de.kirchrath.andy.invoice.data.entity.ProjectStatus;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.invoice.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.invoice.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of andy-project. A rejected project is taken from the invoices that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceTags invoiceTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final InvoiceConverter invoiceConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            InvoiceRepository invoiceRepository,
            InvoiceTags invoiceTags,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            InvoiceConverter invoiceConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceTags = invoiceTags;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
        this.invoiceConverter = invoiceConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(ProjectEventDto event) {
        var projection = projectProjectionRepository.findByProjectId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(projectProjectionConverter.fromEvent(event));
        } else if (projection.get().version() < event.getAudit().getVersion()) {
            projectProjectionRepository.save(projectProjectionConverter.applyEvent(projection.get(), event));
        } else {
            log.debug("Ignored project {} in version {}; version {} was processed already",
                    event.getId(), event.getAudit().getVersion(), projection.get().version());
            return;
        }
        if (projectProjectionConverter.fromEvent(event).status() == ProjectStatus.REJECTED) {
            removeFromInvoices(event);
        }
    }

    private void removeFromInvoices(ProjectEventDto event) {
        invoiceTags.load(invoiceRepository.findByProjectId(event.getId())).forEach(invoice -> {
            var saved = invoiceRepository.save(invoice.toBuilder().projectId(null).build()).toBuilder().tags(invoice.tags()).build();
            eventPublisher.publishEvent(new InvoiceChangedEvent(invoiceConverter.toEventDto(saved)));
        });
    }
}
