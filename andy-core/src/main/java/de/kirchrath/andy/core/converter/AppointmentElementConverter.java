package de.kirchrath.andy.core.converter;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.AppointmentElement;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.dto.AppointmentEventDataDto;
import de.kirchrath.andy.core.dto.AppointmentEventDto;

@Component
public class AppointmentElementConverter {

    private final AppointmentElementMapper appointmentElementMapper;

    public AppointmentElementConverter(AppointmentElementMapper appointmentElementMapper) {
        this.appointmentElementMapper = appointmentElementMapper;
    }

    public AppointmentElement toEntity(UUID outboundEventId, AppointmentEventDataDto data) {
        return appointmentElementMapper.toEntity(outboundEventId, data);
    }

    public AppointmentEventDto toEventDto(OutboundEvent outboundEvent, AppointmentElement element) {
        return appointmentElementMapper.toEventDto(outboundEvent, element);
    }
}
