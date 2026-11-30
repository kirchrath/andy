package de.kirchrath.andy.core.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.core.data.entity.AiProviderType;
import de.kirchrath.andy.core.dto.AiProviderTypeDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AiSettingMapper {

    AiProviderType toEntity(AiProviderTypeDto type);

    AiProviderTypeDto toDto(AiProviderType type);
}
