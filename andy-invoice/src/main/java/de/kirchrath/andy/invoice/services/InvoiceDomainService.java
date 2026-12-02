package de.kirchrath.andy.invoice.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.invoice.converter.InvoiceConverter;
import de.kirchrath.andy.invoice.data.entity.ProjectStatus;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.invoice.dto.LifeAreaDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceListDto;
import de.kirchrath.andy.invoice.dto.InvoiceStatusDto;
import de.kirchrath.andy.invoice.dto.InvoiceUpdateDto;
import de.kirchrath.andy.invoice.exception.ProjectNotAllowedException;
import de.kirchrath.andy.invoice.exception.InvoiceNotFoundException;
import de.kirchrath.andy.invoice.exception.InvoiceVersionConflictException;

@Service
@Transactional
public class InvoiceDomainService {

    /** Due invoices first (invoices without due date last), then in the order they arrived. */
    private static final Sort LIST_ORDER =
            Sort.by(Sort.Order.asc(Invoice::dueDate).nullsLast(), Sort.Order.asc(Invoice::createdDate));

    private static final Sort DUE_ORDER = Sort.by(Sort.Order.asc("dueDate"), Sort.Order.asc("createdDate"));
    private static final int SINGLE_PAGE = 1;

    private final InvoiceRepository invoiceRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final InvoiceTags invoiceTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final InvoiceConverter invoiceConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public InvoiceDomainService(
            InvoiceRepository invoiceRepository,
            ProjectProjectionRepository projectProjectionRepository,
            InvoiceTags invoiceTags,
            JdbcAggregateTemplate aggregateTemplate,
            InvoiceConverter invoiceConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.invoiceRepository = invoiceRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.invoiceTags = invoiceTags;
        this.aggregateTemplate = aggregateTemplate;
        this.invoiceConverter = invoiceConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public InvoiceListDto listInvoices(
            InvoiceStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var criteria = Criteria.where("area").in(invoiceConverter.toAreas(areas));
        if (status != null) {
            criteria = criteria.and("status").is(invoiceConverter.toEntity(status));
        }
        if (project != null) {
            criteria = criteria.and("projectId").is(project);
        }
        if (tag != null) {
            var ids = invoiceTags.idsOf(tag);
            if (ids.isEmpty()) {
                return new InvoiceListDto(List.of(), 0, 0);
            }
            criteria = criteria.and("id").in(ids);
        }
        var invoices = aggregateTemplate.findAll(Query.query(criteria), Invoice.class, pageRequest);
        var items = invoiceTags.load(invoices.getContent()).stream().map(invoiceConverter::toListItemDto).toList();
        return new InvoiceListDto(items, invoices.getTotalPages(), invoices.getTotalElements());
    }

    /** The tags of the invoices of the given areas, sorted, as suggestions for the tags of a invoice. */
    @Transactional(readOnly = true)
    public List<String> listTags(List<LifeAreaDto> areas) {
        var invoices = invoiceRepository.findByAreaIn(invoiceConverter.toAreas(areas), Pageable.unpaged());
        return invoiceTags.tagsOf(invoices.map(Invoice::id).getContent());
    }

    /** The invoices (any status) that are due in [from, to), e.g. for the calendar; the earliest first, in one page. */
    @Transactional(readOnly = true)
    public InvoiceListDto listInvoicesDueInRange(OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        var lifeAreas = invoiceConverter.toAreas(areas);
        var found = project == null
                ? invoiceRepository.findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaIn(
                        from, to, lifeAreas, DUE_ORDER)
                : invoiceRepository.findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaInAndProjectId(
                        from, to, lifeAreas, project, DUE_ORDER);
        var items = invoiceTags.load(found).stream().map(invoiceConverter::toListItemDto).toList();
        return new InvoiceListDto(items, SINGLE_PAGE, items.size());
    }

    @Transactional(readOnly = true)
    public InvoiceDto getInvoice(UUID id) {
        return invoiceConverter.toDto(findInvoice(id));
    }

    public InvoiceDto updateInvoice(UUID id, InvoiceUpdateDto update) {
        var invoice = findInvoice(id);
        if (!invoice.version().equals(update.version())) {
            throw new InvoiceVersionConflictException(id, update.version(), invoice.version());
        }
        checkProject(invoice, update.projectId());
        return save(invoiceConverter.applyUpdate(invoice, update), update.tags());
    }

    public InvoiceDto payInvoice(UUID id) {
        var invoice = findInvoice(id);
        if (invoice.status() == InvoiceStatus.PAID) {
            return invoiceConverter.toDto(invoice);
        }
        return save(invoice.toBuilder().status(InvoiceStatus.PAID).paidDate(timeProvider.now()).edited(true).build());
    }

    public InvoiceDto cancelInvoice(UUID id) {
        var invoice = findInvoice(id);
        if (invoice.status() == InvoiceStatus.CANCELLED) {
            return invoiceConverter.toDto(invoice);
        }
        return save(invoice.toBuilder().status(InvoiceStatus.CANCELLED).paidDate(null).edited(true).build());
    }

    public InvoiceDto reopenInvoice(UUID id) {
        var invoice = findInvoice(id);
        if (invoice.status() == InvoiceStatus.OPEN) {
            return invoiceConverter.toDto(invoice);
        }
        return save(invoice.toBuilder().status(InvoiceStatus.OPEN).paidDate(null).edited(true).build());
    }

    /** A project the invoice has already is always fine; a new one must be active and of the area of the invoice. */
    private void checkProject(Invoice invoice, UUID projectId) {
        if (projectId == null || projectId.equals(invoice.projectId())) {
            return;
        }
        projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.area() == invoice.area() && project.status() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new ProjectNotAllowedException(projectId));
    }

    private Invoice findInvoice(UUID id) {
        return invoiceTags.load(invoiceRepository.findById(id).orElseThrow(() -> new InvoiceNotFoundException(id)));
    }

    private InvoiceDto save(Invoice invoice) {
        return save(invoice, invoice.tags());
    }

    private InvoiceDto save(Invoice invoice, List<String> tags) {
        var saved = invoiceTags.replace(invoiceRepository.save(invoice), tags);
        eventPublisher.publishEvent(new InvoiceChangedEvent(invoiceConverter.toEventDto(saved)));
        return invoiceConverter.toDto(saved);
    }
}
