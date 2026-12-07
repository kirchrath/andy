package de.kirchrath.andy.appointment.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.appointment.services.AppointmentApplicationService;

/** Removes a rejected project from the appointments that still carry it and were not edited. */
@Component
public class AppointmentProjectEventHandler {

    private final AppointmentApplicationService applicationService;

    public AppointmentProjectEventHandler(AppointmentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.project}",
            retryTopic = "${app.kafka.topics.appointment-project-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        if (event.data().status() == ProjectStatusDto.REJECTED) {
            applicationService.removeRejectedProject(event.id());
        }
    }
}
