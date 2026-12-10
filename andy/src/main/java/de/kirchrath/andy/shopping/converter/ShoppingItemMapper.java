package de.kirchrath.andy.shopping.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.shopping.api.ShoppingItemDataDto;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ShoppingItemMapper {

    @Mapping(target = "deleted", constant = "false")
    ShoppingItemDataDto toDataDto(ShoppingItem item);

    AuditDto toAuditDto(ShoppingItem item);

    @Mapping(target = "data", source = "item")
    @Mapping(target = "audit", source = "item")
    ShoppingItemDto toDto(ShoppingItem item);

    @Mapping(target = "data", source = "item")
    @Mapping(target = "audit", source = "item")
    ShoppingItemEventDto toEventDto(ShoppingItem item);
}
