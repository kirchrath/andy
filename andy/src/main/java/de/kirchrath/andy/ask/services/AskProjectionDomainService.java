package de.kirchrath.andy.ask.services;

import java.util.UUID;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentEventSource;
import de.kirchrath.andy.ask.converter.AskItemConverter;
import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.repository.AskItemRepository;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.contract.api.ContractEventSource;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.invoice.api.InvoiceEventSource;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteEventSource;
import de.kirchrath.andy.platform.api.TransactionLock;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectEventSource;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskEventSource;

/**
 * Keeps the items of the tenant of the context up to date: every event of an element or project sets its item; only newer
 * versions change anything, except that an element that is gone is removed at once.
 */
@Service
@Transactional
public class AskProjectionDomainService {

    private static final Logger LOG = LoggerFactory.getLogger(AskProjectionDomainService.class);

    private final AskItemRepository repository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final AskItemConverter converter;
    private final TaskEventSource tasks;
    private final NoteEventSource notes;
    private final AppointmentEventSource appointments;
    private final ProjectEventSource projects;
    private final ContractEventSource contracts;
    private final InvoiceEventSource invoices;
    private final TransactionLock transactionLock;

    public AskProjectionDomainService(AskItemRepository repository, JdbcAggregateTemplate aggregateTemplate,
            AskItemConverter converter, TaskEventSource tasks, NoteEventSource notes, AppointmentEventSource appointments,
            ProjectEventSource projects, ContractEventSource contracts, InvoiceEventSource invoices,
            TransactionLock transactionLock) {
        this.repository = repository;
        this.aggregateTemplate = aggregateTemplate;
        this.converter = converter;
        this.tasks = tasks;
        this.notes = notes;
        this.appointments = appointments;
        this.projects = projects;
        this.contracts = contracts;
        this.invoices = invoices;
        this.transactionLock = transactionLock;
    }

    public void applyTask(TaskEventDto event) {
        apply(event.id(), converter.fromTask(event));
    }

    public void applyNote(NoteEventDto event) {
        apply(event.id(), converter.fromNote(event));
    }

    public void applyAppointment(AppointmentEventDto event) {
        apply(event.id(), converter.fromAppointment(event));
    }

    public void applyContract(ContractEventDto event) {
        apply(event.id(), converter.fromContract(event));
    }

    public void applyInvoice(InvoiceEventDto event) {
        apply(event.id(), converter.fromInvoice(event));
    }

    public void applyProject(ProjectEventDto event) {
        apply(event.id(), converter.fromProject(event));
    }

    /** A {@code null} item is an element that is gone. */
    private void apply(UUID id, AskItem item) {
        var existing = repository.findById(id);
        if (item == null) {
            existing.ifPresent(found -> repository.deleteById(id));
            return;
        }
        if (existing.isPresent() && existing.get().version() >= item.version()) {
            LOG.debug("Ignored {} {} in version {}; version {} was processed already", item.kind(), id, item.version(),
                    existing.get().version());
            return;
        }
        if (existing.isPresent()) {
            aggregateTemplate.update(item);
        } else {
            aggregateTemplate.insert(item);
        }
    }

    /** Builds the items anew from the current data of the modules instead of from the events. */
    public void rebuild() {
        repository.deleteAll();
        Stream.of(
                projects.events().stream().map(converter::fromProject),
                tasks.events().stream().map(converter::fromTask),
                notes.events().stream().map(converter::fromNote),
                appointments.events().stream().map(converter::fromAppointment),
                contracts.events().stream().map(converter::fromContract),
                invoices.events().stream().map(converter::fromInvoice))
                .flatMap(stream -> stream)
                .filter(java.util.Objects::nonNull)
                .forEach(item -> aggregateTemplate.insert(item));
    }

    /** Only tenants without any item are built, so events that arrived meanwhile are not undone. */
    public void rebuildIfEmpty() {
        transactionLock.acquire("ask");
        if (repository.count() == 0) {
            rebuild();
        }
    }
}
