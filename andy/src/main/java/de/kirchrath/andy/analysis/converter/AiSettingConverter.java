package de.kirchrath.andy.analysis.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.data.entity.AiSetting;
import de.kirchrath.andy.analysis.dto.AiSettingDto;
import de.kirchrath.andy.analysis.dto.AiSettingUpdateDto;

@Component
public class AiSettingConverter {

    private final AiSettingMapper mapper;

    public AiSettingConverter(AiSettingMapper mapper) {
        this.mapper = mapper;
    }

    public AiSettingDto toDto(AiSetting setting, boolean ollamaAllowed) {
        return mapper.toDto(setting, ollamaAllowed);
    }

    /** The chosen provider; an empty base URL means the default address of the type. The API key is set separately. */
    public AiSetting applyUpdate(AiSetting setting, AiSettingUpdateDto update) {
        return setting.toBuilder()
                .type(mapper.toEntity(update.type()))
                .baseUrl(blankToNull(update.baseUrl()))
                .model(update.model().trim())
                .askMaxToolCalls(limit(update.askMaxToolCalls(), setting.askMaxToolCalls(), AiSetting.DEFAULT_ASK_MAX_TOOL_CALLS))
                .askMaxResults(limit(update.askMaxResults(), setting.askMaxResults(), AiSetting.DEFAULT_ASK_MAX_RESULTS))
                .build();
    }

    /** The new value, else the one set before, else (a setting that is new) the default. */
    private static int limit(Integer value, int before, int defaultValue) {
        return value != null ? value : before != 0 ? before : defaultValue;
    }

    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
