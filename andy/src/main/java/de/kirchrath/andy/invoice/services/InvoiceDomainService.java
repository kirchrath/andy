package de.kirchrath.andy.invoice.services;

import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import java.util.List;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.api.AnalysisInvoiceEventDto;
import de.kirchrath.andy.invoice.api.InvoiceStatusDto;
import de.kirchrath.andy.invoice.converter.InvoiceConverter;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.invoice.dto.InvoiceContentDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceListDto;
import de.kirchrath.andy.invoice.dto.InvoiceUpdateDto;
import de.kirchrath.andy.invoice.exception.InvoiceNotFoundException;
import de.kirchrath.andy.invoice.exception.InvoiceVersionConflictException;
import de.kirchrath.andy.platform.api.ContractLookup;
import de.kirchrath.andy.platform.api.ContractUnavailableException;
import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.task.api.TaskStatusDto;

/** The invoices of the tenant of the context; every member may change them. */
@Service
@Transactional
public class InvoiceDomainService {

    private static final Comparator<Invoice> OPEN_FIRST_DUE_SOONEST = Comparator
            .comparing((Invoice invoice) -> invoice.status() != InvoiceStatus.OPEN)
            .thenComparing(invoice -> invoice.status() == InvoiceStatus.OPEN ? invoice.dueDate() : null,
                    Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Invoice::createdDate, Comparator.reverseOrder())
            .thenComparing(Invoice::id);

    private final InvoiceRepository repository;
    private final InvoiceConverter converter;
    private final ContractLookup contractLookup;
    private final TimeProvider timeProvider;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public InvoiceDomainService(InvoiceRepository repository, InvoiceConverter converter, ContractLookup contractLookup,
            TimeProvider timeProvider, CurrentUser currentUser, ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.converter = converter;
        this.contractLookup = contractLookup;
        this.timeProvider = timeProvider;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    /** The invoices, optionally only those of a status and of a contract. */
    @Transactional(readOnly = true)
    public InvoiceListDto listInvoices(InvoiceStatusDto status, UUID contractId) {
        var invoices = contractId == null ? repository.findAll() : repository.findByContractId(contractId);
        return new InvoiceListDto(invoices.stream()
                .filter(invoice -> status == null || invoice.status().name().equals(status.name()))
                .sorted(OPEN_FIRST_DUE_SOONEST).map(converter::toDto).toList());
    }

    @Transactional(readOnly = true)
    public InvoiceDto getInvoice(UUID id) {
        return converter.toDto(find(id));
    }

    public InvoiceDto createInvoice(InvoiceContentDto content) {
        checkContract(null, content.contractId());
        return save(converter.toNewInvoice(content, currentUser.id().orElse(null)));
    }

    /** Creates the invoice the analysis found; an event delivered again (same invoice id) changes nothing. */
    public void createFromAnalysis(AnalysisInvoiceEventDto event) {
        if (repository.existsById(event.id())) {
            return;
        }
        var content = new InvoiceContentDto(event.sender(), event.invoiceNumber(), event.amount(), event.currency(),
                event.invoiceDate(), event.dueDate(), null);
        save(converter.toNewInvoice(content, event.triggeredBy()).withId(event.id()));
    }

    public InvoiceDto updateInvoice(UUID id, InvoiceUpdateDto update) {
        var invoice = find(id);
        if (!invoice.version().equals(update.version())) {
            throw new InvoiceVersionConflictException(id, update.version(), invoice.version());
        }
        checkContract(invoice.contractId(), update.content().contractId());
        return save(converter.apply(invoice, update.content()));
    }

    /** The invoice is paid today; its task to pay is done. Paying a paid invoice changes nothing. */
    public InvoiceDto payInvoice(UUID id) {
        var invoice = find(id);
        return invoice.status() == InvoiceStatus.PAID ? converter.toDto(invoice) : save(paid(invoice));
    }

    /** The invoice is open again, e.g. paid by mistake. */
    public InvoiceDto reopenInvoice(UUID id) {
        return save(find(id).toBuilder().status(InvoiceStatus.OPEN).paidDate(null).build());
    }

    /** The invoice does not have to be paid; its task to pay is done. */
    public InvoiceDto cancelInvoice(UUID id) {
        return save(find(id).toBuilder().status(InvoiceStatus.CANCELLED).paidDate(null).build());
    }

    public void deleteInvoice(UUID id) {
        var invoice = find(id);
        repository.delete(invoice);
        eventPublisher.publishEvent(new InvoiceChangedEvent(converter.toDeletedEventDto(invoice), converter.toTaskEvent(invoice, true)));
    }

    /**
     * The task to pay an invoice was completed or reopened: an open invoice is paid, a paid one is open again. A cancelled invoice
     * and an unknown one stay as they are.
     */
    public void applyTaskStatus(UUID invoiceId, TaskStatusDto status) {
        repository.findById(invoiceId).ifPresent(invoice -> {
            if (status == TaskStatusDto.DONE && invoice.status() == InvoiceStatus.OPEN) {
                save(paid(invoice));
            } else if (status == TaskStatusDto.OPEN && invoice.status() == InvoiceStatus.PAID) {
                save(invoice.toBuilder().status(InvoiceStatus.OPEN).paidDate(null).build());
            }
        });
    }

    /** The contract was removed: its invoices stay, without it. */
    public void removeContract(UUID contractId) {
        repository.findByContractId(contractId).forEach(invoice -> save(invoice.toBuilder().contractId(null).build()));
    }

    private Invoice paid(Invoice invoice) {
        return invoice.toBuilder().status(InvoiceStatus.PAID).paidDate(today()).build();
    }

    private void checkContract(UUID current, UUID wanted) {
        if (wanted != null && !wanted.equals(current) && !contractLookup.exists(wanted)) {
            throw new ContractUnavailableException(wanted);
        }
    }

    private Invoice find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new InvoiceNotFoundException(id));
    }

    private InvoiceDto save(Invoice invoice) {
        var saved = repository.save(invoice);
        eventPublisher.publishEvent(new InvoiceChangedEvent(converter.toEventDto(saved), converter.toTaskEvent(saved, false)));
        return converter.toDto(saved);
    }

    private LocalDate today() {
        return timeProvider.now().toLocalDate();
    }

    /** All invoices as events, for the graph to be built anew. */
    @Transactional(readOnly = true)
    public List<InvoiceEventDto> events() {
        return repository.findAll().stream().map(converter::toEventDto).toList();
    }
}
