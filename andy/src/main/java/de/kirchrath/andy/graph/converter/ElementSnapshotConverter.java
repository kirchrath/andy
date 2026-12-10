package de.kirchrath.andy.graph.converter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.contract.api.ContractStatusDto;
import de.kirchrath.andy.graph.config.GraphProperties;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.invoice.api.InvoiceStatusDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskStatusDto;

/**
 * Reads the events of the modules. The day of an element: the due day of a task or an invoice (an invoice without one: the day of
 * the invoice), the day an appointment begins, the day a note was created, the next cancellation day of a contract, each in the
 * configured time zone. Also gives the ids of the hubs, which are derived from name or date, so that every element finds its hub
 * without a lookup.
 */
@Component
public class ElementSnapshotConverter {

    private final GraphProperties graphProperties;

    public ElementSnapshotConverter(GraphProperties graphProperties) {
        this.graphProperties = graphProperties;
    }

    public ElementSnapshot fromTask(TaskEventDto event) {
        var data = event.data();
        return new ElementSnapshot(event.id(), NodeKind.TASK, data.title(), data.status().name(), data.status() == TaskStatusDto.OPEN,
                data.dueDate() == null ? null : dayOf(data.dueDate()), null, event.audit().version(),
                event.audit().lastModifiedDate(), data.projectId(), null, data.tags(), false);
    }

    public ElementSnapshot fromNote(NoteEventDto event) {
        var data = event.data();
        return new ElementSnapshot(event.id(), NodeKind.NOTE, data.title(), data.status().name(), data.status() == NoteStatusDto.ACTIVE,
                dayOf(event.audit().createdDate()), null, event.audit().version(), event.audit().lastModifiedDate(), data.projectId(),
                null, data.tags(), false);
    }

    public ElementSnapshot fromAppointment(AppointmentEventDto event) {
        var data = event.data();
        var start = data.start();
        var until = data.end() != null ? data.end() : data.allDay() ? start.plusDays(1) : start;
        return new ElementSnapshot(event.id(), NodeKind.APPOINTMENT, data.title(), data.status().name(),
                data.status() == AppointmentStatusDto.SCHEDULED, dayOf(start), until, event.audit().version(),
                event.audit().lastModifiedDate(), data.projectId(), null, data.tags(), false);
    }

    public ElementSnapshot fromContract(ContractEventDto event) {
        var data = event.data();
        return new ElementSnapshot(event.id(), NodeKind.CONTRACT, data.title(), data.status().name(),
                data.status() == ContractStatusDto.ACTIVE, data.nextCancellationDate(), null, event.audit().version(),
                event.audit().lastModifiedDate(), null, null, List.of(), data.deleted());
    }

    public ElementSnapshot fromInvoice(InvoiceEventDto event) {
        var data = event.data();
        var day = data.dueDate() != null ? data.dueDate() : data.invoiceDate();
        return new ElementSnapshot(event.id(), NodeKind.INVOICE, data.sender(), data.status().name(),
                data.status() == InvoiceStatusDto.OPEN, day, null, event.audit().version(), event.audit().lastModifiedDate(), null,
                data.contractId(), List.of(), data.deleted());
    }

    public ElementSnapshot fromProject(ProjectEventDto event) {
        var data = event.data();
        return new ElementSnapshot(event.id(), NodeKind.PROJECT, data.name(), data.status().name(),
                data.status() == ProjectStatusDto.ACTIVE, null, null, event.audit().version(), event.audit().lastModifiedDate(), null,
                null, List.of(), data.status() == ProjectStatusDto.REJECTED);
    }

    public UUID tagNodeId(String tag) {
        return hubId("TAG", tag);
    }

    public UUID dayNodeId(LocalDate day) {
        return hubId("DAY", day.toString());
    }

    private LocalDate dayOf(OffsetDateTime dateTime) {
        return dateTime.atZoneSameInstant(graphProperties.timeZone()).toLocalDate();
    }

    private UUID hubId(String kind, String name) {
        return UUID.nameUUIDFromBytes((kind + "|" + name).getBytes(StandardCharsets.UTF_8));
    }
}
