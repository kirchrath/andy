package de.kirchrath.andy.note.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.note.config.TopicProperties;
import de.kirchrath.andy.note.dto.NoteEventDto;
import de.kirchrath.andy.note.services.NoteChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a note on its topic once its change is committed. */
@Slf4j
@Component
public class NoteEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public NoteEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(NoteChangedEvent event) {
        var note = event.note();
        eventPublisher.publish(topicProperties.note(), note.id(), note);
        log.debug("Published note {} in version {}", note.id(), note.audit().version());
    }
}
