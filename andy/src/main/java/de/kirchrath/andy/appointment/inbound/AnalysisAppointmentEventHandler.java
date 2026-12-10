package de.kirchrath.andy.appointment.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.appointment.services.AppointmentApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The appointments the analysis found in the inputs of the tenant. */
@Component
public class AnalysisAppointmentEventHandler {

    private final AppointmentApplicationService applicationService;

    public AnalysisAppointmentEventHandler(AppointmentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-appointment}",
            retryTopic = "${app.kafka.topics.analysis-appointment-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-appointment}")
    public void handle(AnalysisAppointmentEventDto event) {
        applicationService.createFromAnalysis(event);
    }
}
