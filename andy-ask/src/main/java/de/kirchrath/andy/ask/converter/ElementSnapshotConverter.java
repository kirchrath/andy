package de.kirchrath.andy.ask.converter;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.ask.data.entity.AskElement;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.LifeArea;
import de.kirchrath.andy.ask.dto.alert.AlertEventDto;
import de.kirchrath.andy.ask.dto.alert.AlertStatusDto;
import de.kirchrath.andy.ask.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.ask.dto.shopping.ShoppingItemStatusDto;
import de.kirchrath.andy.ask.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.ask.dto.appointment.AppointmentStatusDto;
import de.kirchrath.andy.ask.dto.note.NoteEventDto;
import de.kirchrath.andy.ask.dto.note.NoteStatusDto;
import de.kirchrath.andy.ask.dto.project.ProjectEventDto;
import de.kirchrath.andy.ask.dto.project.ProjectStatusDto;
import de.kirchrath.andy.ask.dto.task.TaskEventDto;
import de.kirchrath.andy.ask.dto.task.TaskStatusDto;

/** Reads the events of the element services and of andy-project. */
@Component
public class ElementSnapshotConverter {

    public ElementSnapshot fromTask(TaskEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(new AskElement(event.getId(), ElementKind.TASK, area(data.getArea().name()),
                data.getTitle(), data.getDescription(), data.getStatus().name(), data.getStatus() == TaskStatusDto.OPEN,
                data.getDueDate(), null, null, false, null, data.getProjectId(), tags(data.getTags()),
                event.getAudit().getVersion(), event.getAudit().getCreatedDate(),
                event.getAudit().getLastModifiedDate()), false);
    }

    public ElementSnapshot fromNote(NoteEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(new AskElement(event.getId(), ElementKind.NOTE, area(data.getArea().name()),
                data.getTitle(), data.getSummary(), data.getStatus().name(), data.getStatus() == NoteStatusDto.ACTIVE,
                null, null, null, false, null, data.getProjectId(), tags(data.getTags()),
                event.getAudit().getVersion(), event.getAudit().getCreatedDate(),
                event.getAudit().getLastModifiedDate()), false);
    }

    /**
     * An appointment is over at its end; without one at the end of its day (all day) or at its start. Whether it is over
     * depends on the time of the question, so {@code active} only says that it is scheduled.
     */
    public ElementSnapshot fromAppointment(AppointmentEventDto event) {
        var data = event.getData();
        var start = data.getStart();
        OffsetDateTime end = data.getEnd() != null ? data.getEnd() : data.getAllDay() ? start.plusDays(1) : start;
        var scheduled = data.getStatus() == AppointmentStatusDto.SCHEDULED;
        return new ElementSnapshot(new AskElement(event.getId(), ElementKind.APPOINTMENT,
                area(data.getArea().name()), data.getTitle(), data.getDescription(), data.getStatus().name(),
                scheduled, null, start, end, Boolean.TRUE.equals(data.getAllDay()),
                data.getLocation(), data.getProjectId(), tags(data.getTags()), event.getAudit().getVersion(),
                event.getAudit().getCreatedDate(), event.getAudit().getLastModifiedDate()), false);
    }

    public ElementSnapshot fromAlert(AlertEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(new AskElement(event.getId(), ElementKind.ALERT, area(data.getArea().name()),
                data.getTitle(), data.getMessage(), data.getStatus().name(), data.getStatus() != AlertStatusDto.RESOLVED,
                null, null, null, false, null, data.getProjectId(), tags(data.getTags()),
                event.getAudit().getVersion(), event.getAudit().getCreatedDate(),
                event.getAudit().getLastModifiedDate()), false);
    }

    /**
     * An item to buy: the amount, the category and the note are given to the model as its text. A removed item is gone, like
     * the elements of a rejected project.
     */
    public ElementSnapshot fromShoppingItem(ShoppingItemEventDto event) {
        var data = event.getData();
        var parts = new ArrayList<String>();
        if (data.getQuantity() != null) {
            parts.add("quantity: " + data.getQuantity().stripTrailingZeros().toPlainString()
                    + (data.getUnit() == null ? "" : " " + data.getUnit()));
        } else if (data.getUnit() != null) {
            parts.add("unit: " + data.getUnit());
        }
        if (data.getCategory() != null) {
            parts.add("category: " + data.getCategory());
        }
        if (data.getNote() != null) {
            parts.add("note: " + data.getNote());
        }
        return new ElementSnapshot(new AskElement(event.getId(), ElementKind.SHOPPING_ITEM, area(data.getArea().name()),
                data.getName(), parts.isEmpty() ? null : String.join("; ", parts), data.getStatus().name(),
                data.getStatus() == ShoppingItemStatusDto.OPEN, null, null, null, false, null, data.getProjectId(),
                List.of(), event.getAudit().getVersion(), event.getAudit().getCreatedDate(),
                event.getAudit().getLastModifiedDate()), data.getStatus() == ShoppingItemStatusDto.REMOVED);
    }

    public ElementSnapshot fromProject(ProjectEventDto event) {
        var data = event.getData();
        return new ElementSnapshot(new AskElement(event.getId(), ElementKind.PROJECT, area(data.getArea().name()),
                data.getName(), data.getDescription(), data.getStatus().name(),
                data.getStatus() == ProjectStatusDto.ACTIVE, null, null, null, false, null, null, List.of(),
                event.getAudit().getVersion(), event.getAudit().getCreatedDate(),
                event.getAudit().getLastModifiedDate()), data.getStatus() == ProjectStatusDto.REJECTED);
    }

    public LifeArea area(String name) {
        return LifeArea.valueOf(name);
    }

    private static List<String> tags(List<String> tags) {
        return tags.stream().distinct().toList();
    }
}
