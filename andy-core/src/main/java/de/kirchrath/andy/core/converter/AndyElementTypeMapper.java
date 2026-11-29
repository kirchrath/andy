package de.kirchrath.andy.core.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.dto.AndyElementTypeDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AndyElementTypeMapper {

    AndyElementType toEntity(AndyElementTypeDto type);
}
