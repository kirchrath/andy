package de.kirchrath.andy.ask.converter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.task.api.TaskEventDto;

/** Reads the events of the modules into items; the body is the text a search looks at. A removed element or rejected project has no item. */
@Component
public class AskItemConverter {

    private final AskProperties properties;

    public AskItemConverter(AskProperties properties) {
        this.properties = properties;
    }

    public AskItem fromTask(TaskEventDto event) {
        var data = event.data();
        return new AskItem(event.id(), AskKind.TASK, data.title(), text(data.description()), data.status().name(),
                data.status() == de.kirchrath.andy.task.api.TaskStatusDto.OPEN, data.dueDate(), null, data.projectId(),
                tags(data.tags()), event.audit().version(), event.audit().lastModifiedDate());
    }

    public AskItem fromNote(NoteEventDto event) {
        var data = event.data();
        return new AskItem(event.id(), AskKind.NOTE, data.title(), text(data.summary()), data.status().name(),
                data.status() == de.kirchrath.andy.note.api.NoteStatusDto.ACTIVE, event.audit().createdDate(), null,
                data.projectId(), tags(data.tags()), event.audit().version(), event.audit().lastModifiedDate());
    }

    public AskItem fromAppointment(AppointmentEventDto event) {
        var data = event.data();
        var body = join(data.location(), data.description());
        return new AskItem(event.id(), AskKind.APPOINTMENT, data.title(), body, data.status().name(),
                data.status() == de.kirchrath.andy.appointment.api.AppointmentStatusDto.SCHEDULED, data.start(), data.end(),
                data.projectId(), tags(data.tags()), event.audit().version(), event.audit().lastModifiedDate());
    }

    /** {@code null} for a removed contract. */
    public AskItem fromContract(ContractEventDto event) {
        var data = event.data();
        if (data.deleted()) {
            return null;
        }
        var body = join(data.provider(), data.contractNumber(),
                data.costAmount() == null ? null : data.costAmount().toPlainString() + " " + text(data.costCurrency())
                        + (data.costInterval() == null ? "" : " " + data.costInterval().name()),
                data.endDate() == null ? null : "ends " + data.endDate());
        return new AskItem(event.id(), AskKind.CONTRACT, data.title(), body, data.status().name(),
                data.status() == de.kirchrath.andy.contract.api.ContractStatusDto.ACTIVE, startOf(data.nextCancellationDate()),
                null, null, List.of(), event.audit().version(), event.audit().lastModifiedDate());
    }

    /** {@code null} for a removed invoice. */
    public AskItem fromInvoice(InvoiceEventDto event) {
        var data = event.data();
        if (data.deleted()) {
            return null;
        }
        var body = join(data.invoiceNumber(),
                data.amount() == null ? null : data.amount().toPlainString() + " " + text(data.currency()),
                data.invoiceDate() == null ? null : "invoice date " + data.invoiceDate(),
                data.paidDate() == null ? null : "paid " + data.paidDate());
        var day = data.dueDate() != null ? data.dueDate() : data.invoiceDate();
        return new AskItem(event.id(), AskKind.INVOICE, data.sender(), body, data.status().name(),
                data.status() == de.kirchrath.andy.invoice.api.InvoiceStatusDto.OPEN, startOf(day), null, null, List.of(),
                event.audit().version(), event.audit().lastModifiedDate());
    }

    /** {@code null} for a rejected project. */
    public AskItem fromProject(ProjectEventDto event) {
        var data = event.data();
        if (data.status() == ProjectStatusDto.REJECTED) {
            return null;
        }
        return new AskItem(event.id(), AskKind.PROJECT, data.name(), text(data.description()), data.status().name(),
                data.status() == ProjectStatusDto.ACTIVE, null, null, null, List.of(), event.audit().version(),
                event.audit().lastModifiedDate());
    }

    private OffsetDateTime startOf(LocalDate day) {
        return day == null ? null : day.atStartOfDay(properties.timeZone()).toOffsetDateTime();
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static String join(String... parts) {
        return Stream.of(parts).filter(Objects::nonNull).filter(part -> !part.isBlank()).collect(Collectors.joining("\n"));
    }

    private static List<String> tags(List<String> tags) {
        return tags == null ? List.of() : tags;
    }
}
