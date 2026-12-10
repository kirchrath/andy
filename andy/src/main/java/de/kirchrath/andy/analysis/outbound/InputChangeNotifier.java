package de.kirchrath.andy.analysis.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.analysis.config.AnalysisPushProperties;
import de.kirchrath.andy.analysis.dto.InputChangedDto;
import de.kirchrath.andy.analysis.services.InputChangedEvent;
import de.kirchrath.andy.platform.api.Push;

/** Tells the members of the tenant once an input was given or changed. */
@Component
public class InputChangeNotifier {

    private final Push push;
    private final AnalysisPushProperties paths;

    public InputChangeNotifier(Push push, AnalysisPushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(InputChangedEvent event) {
        push.toTenant(paths.inputs(), new InputChangedDto(event.id()));
    }
}
