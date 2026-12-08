package de.kirchrath.andy.source.outbound;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.source.api.SourceAppointmentEventDto;
import de.kirchrath.andy.source.api.SourceTaskEventDto;
import de.kirchrath.andy.source.config.SourceTopicProperties;
import de.kirchrath.andy.source.data.entity.SourceElementKind;

/** Hands the appointments and tasks a calendar source read to the modules that keep them. */
@Component
public class SourceElementPublisher {

    private final EventPublisher eventPublisher;
    private final SourceTopicProperties topics;

    public SourceElementPublisher(EventPublisher eventPublisher, SourceTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    public void publish(CalendarEntry entry, UUID id, UUID sourceId, String triggeredBy, long revision) {
        switch (entry) {
            case CalendarEntry.Event event -> eventPublisher.publish(topics.sourceAppointment(), id,
                    new SourceAppointmentEventDto(id, sourceId, triggeredBy, revision, false, event.title(), event.start(), event.end(),
                            event.allDay(), event.location(), event.description()));
            case CalendarEntry.Todo todo -> eventPublisher.publish(topics.sourceTask(), id,
                    new SourceTaskEventDto(id, sourceId, triggeredBy, revision, false, todo.title(), todo.description(), todo.dueDate(),
                            todo.priority(), todo.completed()));
        }
    }

    /** The entry is gone from the source. */
    public void publishDeleted(SourceElementKind kind, UUID id, UUID sourceId, String triggeredBy, long revision) {
        if (kind == SourceElementKind.APPOINTMENT) {
            eventPublisher.publish(topics.sourceAppointment(), id,
                    new SourceAppointmentEventDto(id, sourceId, triggeredBy, revision, true, null, null, null, false, null, null));
        } else {
            eventPublisher.publish(topics.sourceTask(), id,
                    new SourceTaskEventDto(id, sourceId, triggeredBy, revision, true, null, null, null, null, false));
        }
    }
}
