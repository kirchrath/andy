package de.kirchrath.andy.note.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.note.config.NoteTopicProperties;
import de.kirchrath.andy.note.services.NoteChangedEvent;

/** Publishes the full state of a note once its change is committed. */
@Component
public class NoteEventPublisher {

    private final EventPublisher eventPublisher;
    private final NoteTopicProperties topics;

    public NoteEventPublisher(EventPublisher eventPublisher, NoteTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(NoteChangedEvent event) {
        eventPublisher.publish(topics.note(), event.note().id(), event.note());
    }
}
