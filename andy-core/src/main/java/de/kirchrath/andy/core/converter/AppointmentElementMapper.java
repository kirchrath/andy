package de.kirchrath.andy.core.converter;

import java.util.UUID;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.core.data.entity.AppointmentElement;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.ElementOriginDto;
import de.kirchrath.andy.core.dto.AppointmentEventDataDto;
import de.kirchrath.andy.core.dto.AppointmentEventDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AppointmentElementMapper {

    @Mapping(target = "id", ignore = true)
    // EntityWithId#withId looks like a fluent setter to MapStruct; the id is set by EntityIdCallback.
    @Mapping(target = "withId", ignore = true)
    @Mapping(target = "createdDate", ignore = true)
    @Mapping(target = "lastModifiedDate", ignore = true)
    @Mapping(target = "version", ignore = true)
    AppointmentElement toEntity(UUID outboundEventId, AppointmentEventDataDto data);

    @Mapping(target = "id", source = "outboundEvent.id")
    @Mapping(target = "audit", source = "outboundEvent")
    @Mapping(target = "area", source = "outboundEvent.area")
    @Mapping(target = "projectId", source = "outboundEvent.projectId")
    @Mapping(target = "origin", source = "outboundEvent")
    @Mapping(target = "data", source = "element")
    AppointmentEventDto toEventDto(OutboundEvent outboundEvent, AppointmentElement element);

    AppointmentEventDataDto toDataDto(AppointmentElement element);

    AuditDto toAuditDto(OutboundEvent outboundEvent);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(OutboundEvent outboundEvent);
}
