package de.kirchrath.andy.appointment.inbound;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentEventSource;
import de.kirchrath.andy.appointment.services.AppointmentApplicationService;

@Component
public class AppointmentEventSourceProvider implements AppointmentEventSource {

    private final AppointmentApplicationService applicationService;

    public AppointmentEventSourceProvider(AppointmentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<AppointmentEventDto> events() {
        return applicationService.events();
    }
}
