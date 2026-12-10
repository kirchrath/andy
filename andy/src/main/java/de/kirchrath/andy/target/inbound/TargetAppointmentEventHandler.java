package de.kirchrath.andy.target.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;

/** The appointments of the tenant, to be copied to the targets of the members who triggered them. */
@Component
public class TargetAppointmentEventHandler {

    private final TargetSyncApplicationService applicationService;

    public TargetAppointmentEventHandler(TargetSyncApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.appointment}",
            retryTopic = "${app.kafka.topics.target-appointment-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.appointment}")
    public void handle(AppointmentEventDto event) {
        applicationService.collect(event);
    }
}
