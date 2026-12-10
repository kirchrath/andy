package de.kirchrath.andy.target.converter;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.target.dto.TargetElement;
import de.kirchrath.andy.target.dto.TargetPriority;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Makes the neutral {@link TargetElement} of an event, and reads and writes it as JSON. */
@Component
public class TargetElementConverter {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public TargetElement toElement(TaskEventDto event, String link) {
        var data = event.data();
        return new TargetElement(event.id(), event.audit().version(), data.title(), data.description(), link, null, null,
                false, null, false, data.dueDate(), TargetPriority.valueOf(data.priority().name()),
                data.status() == TaskStatusDto.DONE, data.completedDate(), data.tags(), false, false);
    }

    public TargetElement toElement(AppointmentEventDto event, String link) {
        var data = event.data();
        return new TargetElement(event.id(), event.audit().version(), data.title(), data.description(), link, data.start(),
                data.end(), data.allDay(), data.location(), data.status() == AppointmentStatusDto.CANCELLED, null, null,
                false, null, data.tags(), false, false);
    }

    public TargetElement toElement(NoteEventDto event, String link) {
        var data = event.data();
        return new TargetElement(event.id(), event.audit().version(), data.title(), data.summary(), link, null, null, false,
                null, false, null, null, false, null, data.tags(), data.status() == NoteStatusDto.ARCHIVED, false);
    }

    /** The quantity goes before the text when it is more than one. */
    public TargetElement toElement(ShoppingItemEventDto event, String link) {
        var data = event.data();
        var title = data.quantity() > 1 ? data.quantity() + "× " + data.text() : data.text();
        return new TargetElement(event.id(), event.audit().version(), title, null, link, null, null, false, null, false,
                null, TargetPriority.NORMAL, data.checked(), data.checkedDate(), List.of(), false, data.deleted());
    }

    public String toJson(TargetElement element) {
        return jsonMapper.writeValueAsString(element);
    }

    public TargetElement fromJson(String json) {
        try {
            return jsonMapper.readValue(json, TargetElement.class);
        } catch (JacksonException e) {
            throw new IllegalStateException("The element to send cannot be read", e);
        }
    }
}
