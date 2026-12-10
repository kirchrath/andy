package de.kirchrath.andy.appointment.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.appointment.config.AppointmentPushProperties;
import de.kirchrath.andy.appointment.dto.AppointmentChangedDto;
import de.kirchrath.andy.appointment.services.AppointmentChangedEvent;

/** Sends a signal to the members of the tenant once the change of an appointment is committed. */
@Component
public class AppointmentChangeNotifier {

    private final Push push;
    private final AppointmentPushProperties paths;

    public AppointmentChangeNotifier(Push push, AppointmentPushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(AppointmentChangedEvent event) {
        push.toTenant(paths.appointments(), new AppointmentChangedDto(event.appointment().id()));
    }
}
