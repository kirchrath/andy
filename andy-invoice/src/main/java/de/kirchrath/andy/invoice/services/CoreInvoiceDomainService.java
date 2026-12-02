package de.kirchrath.andy.invoice.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.invoice.converter.InvoiceConverter;
import de.kirchrath.andy.invoice.data.entity.CoreInvoiceProjection;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceSource;
import de.kirchrath.andy.invoice.data.entity.ProjectStatus;
import de.kirchrath.andy.invoice.data.repository.CoreInvoiceProjectionRepository;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.invoice.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.invoice.dto.core.InvoiceEventDto;
import lombok.extern.slf4j.Slf4j;

/** Processes invoice events of andy-core: only newer versions pass the projection and create or update the invoice. */
@Slf4j
@Service
@Transactional
public class CoreInvoiceDomainService {

    private final CoreInvoiceProjectionRepository projectionRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final InvoiceRepository invoiceRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final InvoiceTags invoiceTags;
    private final InvoiceConverter invoiceConverter;
    private final ApplicationEventPublisher eventPublisher;

    public CoreInvoiceDomainService(
            CoreInvoiceProjectionRepository projectionRepository,
            ProjectProjectionRepository projectProjectionRepository,
            InvoiceRepository invoiceRepository,
            JdbcAggregateTemplate aggregateTemplate,
            InvoiceTags invoiceTags,
            InvoiceConverter invoiceConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectionRepository = projectionRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.invoiceRepository = invoiceRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.invoiceTags = invoiceTags;
        this.invoiceConverter = invoiceConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(InvoiceEventDto event) {
        var coreVersion = event.getAudit().getVersion();
        var projection = projectionRepository.findByCoreInvoiceId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(new CoreInvoiceProjection(null, event.getId(), coreVersion));
            publish(invoiceTags.replace(
                    invoiceRepository.save(invoiceConverter.fromCore(event, usableProject(event))), event.getData().getTags()));
            return;
        }
        if (projection.get().version() >= coreVersion) {
            log.debug("Ignored core invoice {} in version {}; version {} was processed already",
                    event.getId(), coreVersion, projection.get().version());
            return;
        }
        projectionRepository.save(projection.get().withVersion(coreVersion));
        var invoice = invoiceTags.load(invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, event.getId()).orElseThrow());
        if (invoice.edited()) {
            log.debug("Kept edited invoice {}; core invoice {} version {} is not applied", invoice.id(), event.getId(),
                    coreVersion);
            return;
        }
        publish(invoiceTags.replace(
                invoiceRepository.save(invoiceConverter.applyCore(invoice, event, usableProject(event))), event.getData().getTags()));
    }

    /** A project that was rejected already (its event can overtake the one of the invoice) is not assigned. */
    private UUID usableProject(InvoiceEventDto event) {
        var projectId = event.getProjectId();
        if (projectId == null) {
            return null;
        }
        return projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.status() == ProjectStatus.REJECTED)
                .isPresent() ? null : projectId;
    }

    private void publish(Invoice invoice) {
        eventPublisher.publishEvent(new InvoiceChangedEvent(invoiceConverter.toEventDto(invoice)));
    }
}
