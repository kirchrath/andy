package de.kirchrath.andy.ask.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.ask.dto.AskItemDto;
import de.kirchrath.andy.ask.dto.AskKindDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AskItemMapper {

    AskItemDto toDto(AskItem item);

    AskKind toEntity(AskKindDto kind);
}
