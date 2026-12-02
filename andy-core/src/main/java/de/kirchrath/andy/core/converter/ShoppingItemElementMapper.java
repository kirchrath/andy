package de.kirchrath.andy.core.converter;

import java.util.UUID;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.core.data.entity.ShoppingItemElement;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.ElementOriginDto;
import de.kirchrath.andy.core.dto.ShoppingItemEventDataDto;
import de.kirchrath.andy.core.dto.ShoppingItemEventDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ShoppingItemElementMapper {

    @Mapping(target = "id", ignore = true)
    // EntityWithId#withId looks like a fluent setter to MapStruct; the id is set by EntityIdCallback.
    @Mapping(target = "withId", ignore = true)
    @Mapping(target = "createdDate", ignore = true)
    @Mapping(target = "lastModifiedDate", ignore = true)
    @Mapping(target = "version", ignore = true)
    ShoppingItemElement toEntity(UUID outboundEventId, ShoppingItemEventDataDto data);

    @Mapping(target = "id", source = "outboundEvent.id")
    @Mapping(target = "audit", source = "outboundEvent")
    @Mapping(target = "area", source = "outboundEvent.area")
    @Mapping(target = "projectId", source = "outboundEvent.projectId")
    @Mapping(target = "origin", source = "outboundEvent")
    @Mapping(target = "data", source = "element")
    ShoppingItemEventDto toEventDto(OutboundEvent outboundEvent, ShoppingItemElement element);

    ShoppingItemEventDataDto toDataDto(ShoppingItemElement element);

    AuditDto toAuditDto(OutboundEvent outboundEvent);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(OutboundEvent outboundEvent);
}
