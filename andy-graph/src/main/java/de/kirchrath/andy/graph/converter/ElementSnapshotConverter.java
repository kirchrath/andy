package de.kirchrath.andy.graph.converter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.graph.config.GraphProperties;
import de.kirchrath.andy.graph.data.entity.LifeArea;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.graph.dto.alert.AlertEventDto;
import de.kirchrath.andy.graph.dto.alert.AlertStatusDto;
import de.kirchrath.andy.graph.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.graph.dto.appointment.AppointmentStatusDto;
import de.kirchrath.andy.graph.dto.contract.ContractEventDto;
import de.kirchrath.andy.graph.dto.contract.ContractStatusDto;
import de.kirchrath.andy.graph.dto.invoice.InvoiceEventDto;
import de.kirchrath.andy.graph.dto.invoice.InvoiceStatusDto;
import de.kirchrath.andy.graph.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.graph.dto.shopping.ShoppingItemStatusDto;
import de.kirchrath.andy.graph.dto.note.NoteEventDto;
import de.kirchrath.andy.graph.dto.note.NoteStatusDto;
import de.kirchrath.andy.graph.dto.project.ProjectEventDto;
import de.kirchrath.andy.graph.dto.project.ProjectStatusDto;
import de.kirchrath.andy.graph.dto.task.TaskEventDto;
import de.kirchrath.andy.graph.dto.task.TaskStatusDto;

/**
 * Reads the events of the element services and of andy-project. The day of an element: the due day of a task (if it has
 * one), the due day of an invoice, the cancellation deadline of a contract (if it has one), the day an item to buy was created, the day an appointment begins, the day a note or alert was created, each in the configured time zone. Also gives
 * the ids of the hubs, which are derived from area and name or date, so that every element finds its hub without
 * a lookup.
 */
@Component
public class ElementSnapshotConverter {

    private final GraphProperties graphProperties;

    public ElementSnapshotConverter(GraphProperties graphProperties) {
        this.graphProperties = graphProperties;
    }

    public ElementSnapshot fromTask(TaskEventDto event) {
        var data = event.getData();
        var day = data.getDueDate() == null ? null : dayOf(data.getDueDate());
        return new ElementSnapshot(event.getId(), NodeKind.TASK, area(data.getArea().name()), data.getTitle(),
                data.getStatus().name(), data.getStatus() == TaskStatusDto.OPEN, day, null,
                event.getAudit().getVersion(), event.getAudit().getLastModifiedDate(), data.getProjectId(),
                data.getTags(), false);
    }

    public ElementSnapshot fromNote(NoteEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(event.getId(), NodeKind.NOTE, area(data.getArea().name()), data.getTitle(),
                data.getStatus().name(), data.getStatus() == NoteStatusDto.ACTIVE,
                dayOf(event.getAudit().getCreatedDate()), null, event.getAudit().getVersion(),
                event.getAudit().getLastModifiedDate(), data.getProjectId(), data.getTags(), false);
    }

    public ElementSnapshot fromAppointment(AppointmentEventDto event) {
        var data = event.getData();
        var start = data.getStart();
        var until = data.getEnd() != null ? data.getEnd() : data.getAllDay() ? start.plusDays(1) : start;
        return new ElementSnapshot(event.getId(), NodeKind.APPOINTMENT, area(data.getArea().name()), data.getTitle(),
                data.getStatus().name(), data.getStatus() == AppointmentStatusDto.SCHEDULED, dayOf(start), until,
                event.getAudit().getVersion(), event.getAudit().getLastModifiedDate(), data.getProjectId(),
                data.getTags(), false);
    }

    public ElementSnapshot fromAlert(AlertEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(event.getId(), NodeKind.ALERT, area(data.getArea().name()), data.getTitle(),
                data.getStatus().name(), data.getStatus() != AlertStatusDto.RESOLVED,
                dayOf(event.getAudit().getCreatedDate()), null, event.getAudit().getVersion(),
                event.getAudit().getLastModifiedDate(), data.getProjectId(), data.getTags(), false);
    }

    public ElementSnapshot fromInvoice(InvoiceEventDto event) {
        var data = event.getData();
        var day = data.getDueDate() == null ? null : dayOf(data.getDueDate());
        return new ElementSnapshot(event.getId(), NodeKind.INVOICE, area(data.getArea().name()), data.getIssuer(),
                data.getStatus().name(), data.getStatus() == InvoiceStatusDto.OPEN, day, null,
                event.getAudit().getVersion(), event.getAudit().getLastModifiedDate(), data.getProjectId(),
                data.getTags(), false);
    }

    public ElementSnapshot fromContract(ContractEventDto event) {
        var data = event.getData();
        var day = data.getCancellationDeadline() == null ? null : dayOf(data.getCancellationDeadline());
        return new ElementSnapshot(event.getId(), NodeKind.CONTRACT, area(data.getArea().name()), data.getTitle(),
                data.getStatus().name(), data.getStatus() == ContractStatusDto.ACTIVE, day, null,
                event.getAudit().getVersion(), event.getAudit().getLastModifiedDate(), data.getProjectId(),
                data.getTags(), false);
    }

    /** An item that was removed from the list leaves the graph, like the elements of a rejected project. */
    public ElementSnapshot fromShoppingItem(ShoppingItemEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(event.getId(), NodeKind.SHOPPING_ITEM, area(data.getArea().name()), data.getName(),
                data.getStatus().name(), data.getStatus() == ShoppingItemStatusDto.OPEN,
                dayOf(event.getAudit().getCreatedDate()), null, event.getAudit().getVersion(),
                event.getAudit().getLastModifiedDate(), data.getProjectId(), List.of(),
                data.getStatus() == ShoppingItemStatusDto.REMOVED);
    }

    public ElementSnapshot fromProject(ProjectEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(event.getId(), NodeKind.PROJECT, area(data.getArea().name()), data.getName(),
                data.getStatus().name(), data.getStatus() == ProjectStatusDto.ACTIVE, null, null,
                event.getAudit().getVersion(), event.getAudit().getLastModifiedDate(), null, List.of(),
                data.getStatus() == ProjectStatusDto.REJECTED);
    }

    public LifeArea area(String name) {
        return LifeArea.valueOf(name);
    }

    public UUID tagNodeId(LifeArea area, String tag) {
        return hubId("TAG", area, tag);
    }

    public UUID dayNodeId(LifeArea area, LocalDate day) {
        return hubId("DAY", area, day.toString());
    }

    private LocalDate dayOf(OffsetDateTime dateTime) {
        return dateTime.atZoneSameInstant(graphProperties.timeZone()).toLocalDate();
    }

    private UUID hubId(String kind, LifeArea area, String name) {
        return UUID.nameUUIDFromBytes((kind + "|" + area + "|" + name).getBytes(StandardCharsets.UTF_8));
    }
}
