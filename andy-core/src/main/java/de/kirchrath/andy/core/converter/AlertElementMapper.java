package de.kirchrath.andy.core.converter;

import java.util.UUID;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.core.data.entity.AlertElement;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.ElementOriginDto;
import de.kirchrath.andy.core.dto.AlertEventDataDto;
import de.kirchrath.andy.core.dto.AlertEventDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AlertElementMapper {

    @Mapping(target = "id", ignore = true)
    // EntityWithId#withId looks like a fluent setter to MapStruct; the id is set by EntityIdCallback.
    @Mapping(target = "withId", ignore = true)
    @Mapping(target = "createdDate", ignore = true)
    @Mapping(target = "lastModifiedDate", ignore = true)
    @Mapping(target = "version", ignore = true)
    AlertElement toEntity(UUID outboundEventId, AlertEventDataDto data);

    @Mapping(target = "id", source = "outboundEvent.id")
    @Mapping(target = "audit", source = "outboundEvent")
    @Mapping(target = "area", source = "outboundEvent.area")
    @Mapping(target = "projectId", source = "outboundEvent.projectId")
    @Mapping(target = "origin", source = "outboundEvent")
    @Mapping(target = "data", source = "element")
    AlertEventDto toEventDto(OutboundEvent outboundEvent, AlertElement element);

    AlertEventDataDto toDataDto(AlertElement element);

    AuditDto toAuditDto(OutboundEvent outboundEvent);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(OutboundEvent outboundEvent);
}
