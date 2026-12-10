package de.kirchrath.andy.appointment.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.appointment.api.AppointmentDataDto;
import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentListItemDto;
import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.platform.api.ElementOriginDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AppointmentMapper {

    @Mapping(target = "origin", source = ".",
            conditionExpression = "java(appointment.originSourceId() != null || appointment.originFrom() != null || appointment.originSubject() != null)")
    AppointmentDataDto toDataDto(Appointment appointment);

    AuditDto toAuditDto(Appointment appointment);

    @Mapping(target = "data", source = "appointment")
    @Mapping(target = "audit", source = "appointment")
    AppointmentDto toDto(Appointment appointment);

    @Mapping(target = "audit", source = "appointment")
    @Mapping(target = "data", source = "appointment")
    AppointmentEventDto toEventDto(Appointment appointment);

    AppointmentListItemDto toListItemDto(Appointment appointment);

    @Mapping(target = "sourceId", source = "originSourceId")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Appointment appointment);
}
