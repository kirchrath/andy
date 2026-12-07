package de.kirchrath.andy.note.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.note.config.NotePushProperties;
import de.kirchrath.andy.note.dto.NoteChangedDto;
import de.kirchrath.andy.note.services.NoteChangedEvent;

/** Sends a signal to the members of the tenant once the change of a note is committed. */
@Component
public class NoteChangeNotifier {

    private final Push push;
    private final NotePushProperties paths;

    public NoteChangeNotifier(Push push, NotePushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(NoteChangedEvent event) {
        push.toTenant(paths.notes(), new NoteChangedDto(event.note().id()));
    }
}
