package de.kirchrath.andy.appointment.api;

import java.util.List;

/** Reads the appointments of the tenant of the context as events; implemented in the appointment module, used to build the graph anew. */
public interface AppointmentEventSource {

    List<AppointmentEventDto> events();
}
