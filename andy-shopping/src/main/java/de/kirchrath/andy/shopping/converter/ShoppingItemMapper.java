package de.kirchrath.andy.shopping.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.Mapping;

import de.kirchrath.andy.shopping.data.entity.LifeArea;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemStatus;
import de.kirchrath.andy.shopping.dto.AuditDto;
import de.kirchrath.andy.shopping.dto.LifeAreaDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDataDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemEventDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemStatusDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ShoppingItemMapper {

    ShoppingItemDataDto toDataDto(ShoppingItem shoppingItem);

    AuditDto toAuditDto(ShoppingItem shoppingItem);

    @Mapping(target = "data", source = "shoppingItem")
    @Mapping(target = "audit", source = "shoppingItem")
    ShoppingItemDto toDto(ShoppingItem shoppingItem);

    @Mapping(target = "audit", source = "shoppingItem")
    @Mapping(target = "data", source = "shoppingItem")
    ShoppingItemEventDto toEventDto(ShoppingItem shoppingItem);

    ShoppingItemListItemDto toListItemDto(ShoppingItem shoppingItem);

    ShoppingItemStatus toEntity(ShoppingItemStatusDto status);

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.shopping.dto.core.LifeAreaDto area);
}
