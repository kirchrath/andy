package de.kirchrath.andy.analysis.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.data.entity.AiSetting;
import de.kirchrath.andy.analysis.dto.AiProviderTypeDto;
import de.kirchrath.andy.analysis.dto.AiSettingDto;
import de.kirchrath.andy.platform.api.AuditDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AiSettingMapper {

    @Mapping(target = "apiKeySet", expression = "java(setting.apiKey() != null)")
    @Mapping(target = "audit", source = "setting")
    AiSettingDto toDto(AiSetting setting, boolean ollamaAllowed);

    AuditDto toAuditDto(AiSetting setting);

    AiProviderType toEntity(AiProviderTypeDto type);
}
