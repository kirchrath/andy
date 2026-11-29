package de.kirchrath.andy.appointment.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.OriginSource;
import de.kirchrath.andy.appointment.data.entity.LifeArea;
import de.kirchrath.andy.appointment.dto.AppointmentDataDto;
import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentEventDto;
import de.kirchrath.andy.appointment.dto.AppointmentListItemDto;
import de.kirchrath.andy.appointment.dto.AuditDto;
import de.kirchrath.andy.appointment.dto.ElementOriginDto;
import de.kirchrath.andy.appointment.dto.LifeAreaDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AppointmentMapper {

    @Mapping(target = "origin", source = ".", conditionExpression = "java(appointment.originSource() != null)")
    AppointmentDataDto toDataDto(Appointment appointment);

    AuditDto toAuditDto(Appointment appointment);

    @Mapping(target = "data", source = "appointment")
    @Mapping(target = "audit", source = "appointment")
    AppointmentDto toDto(Appointment appointment);

    @Mapping(target = "audit", source = "appointment")
    @Mapping(target = "data", source = "appointment")
    AppointmentEventDto toEventDto(Appointment appointment);

    AppointmentListItemDto toListItemDto(Appointment appointment);

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.appointment.dto.core.LifeAreaDto area);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Appointment appointment);

    OriginSource toEntity(de.kirchrath.andy.appointment.dto.core.InboundEventSourceDto source);
}
