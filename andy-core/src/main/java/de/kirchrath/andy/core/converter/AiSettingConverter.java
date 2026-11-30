package de.kirchrath.andy.core.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.AiSetting;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.dto.AiSettingDataDto;
import de.kirchrath.andy.core.dto.AiSettingListItemDto;

@Component
public class AiSettingConverter {

    private final AiSettingMapper aiSettingMapper;
    private final LifeAreaConverter lifeAreaConverter;

    public AiSettingConverter(AiSettingMapper aiSettingMapper, LifeAreaConverter lifeAreaConverter) {
        this.aiSettingMapper = aiSettingMapper;
        this.lifeAreaConverter = lifeAreaConverter;
    }

    /** The entry of an area; without setting the area has no provider yet. */
    public AiSettingListItemDto toListItem(LifeArea area, AiSetting setting, boolean apiKeySet) {
        var data = setting == null
                ? null
                : new AiSettingDataDto(aiSettingMapper.toDto(setting.type()), setting.baseUrl(), setting.model());
        return new AiSettingListItemDto(lifeAreaConverter.toDto(area), data, apiKeySet);
    }

    /** The setting of an area as the data of the request says it; an empty address means the default of the type. */
    public AiSetting toEntity(LifeArea area, AiSettingDataDto data) {
        var baseUrl = data.baseUrl() == null || data.baseUrl().isBlank() ? null : data.baseUrl();
        return AiSetting.builder()
                .area(area)
                .type(aiSettingMapper.toEntity(data.type()))
                .baseUrl(baseUrl)
                .model(data.model())
                .build();
    }
}
