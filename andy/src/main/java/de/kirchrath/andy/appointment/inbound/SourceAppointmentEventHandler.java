package de.kirchrath.andy.appointment.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.services.AppointmentApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.source.api.SourceAppointmentEventDto;

/** The appointments the calendar sources of the tenant read. */
@Component
public class SourceAppointmentEventHandler {

    private final AppointmentApplicationService applicationService;

    public SourceAppointmentEventHandler(AppointmentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.source-appointment}",
            retryTopic = "${app.kafka.topics.source-appointment-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.source-appointment}")
    public void handle(SourceAppointmentEventDto event) {
        applicationService.applyFromSource(event);
    }
}
