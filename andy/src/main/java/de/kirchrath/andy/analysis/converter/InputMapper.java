package de.kirchrath.andy.analysis.converter;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.analysis.data.entity.Input;
import de.kirchrath.andy.analysis.data.entity.InputElement;
import de.kirchrath.andy.analysis.dto.InputElementDto;
import de.kirchrath.andy.analysis.dto.InputListItemDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface InputMapper {

    InputListItemDto toListItemDto(Input input, List<InputElementDto> elements);

    InputElementDto toElementDto(InputElement element);
}
