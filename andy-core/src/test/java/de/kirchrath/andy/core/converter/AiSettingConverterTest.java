package de.kirchrath.andy.core.converter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import de.kirchrath.andy.core.data.entity.AiProviderType;
import de.kirchrath.andy.core.data.entity.AiSetting;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.dto.AiProviderTypeDto;
import de.kirchrath.andy.core.dto.AiSettingDataDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;

class AiSettingConverterTest {

    private final AiSettingConverter converter =
            new AiSettingConverter(new AiSettingMapperImpl(), new LifeAreaConverter(new LifeAreaMapperImpl()));

    @ParameterizedTest
    @EnumSource(AiProviderTypeDto.class)
    void thatEveryTypeShouldBeConvertedByName(AiProviderTypeDto type) {
        // when
        var setting = converter.toEntity(LifeArea.WORK, new AiSettingDataDto(type, "http://x", "m"));

        // then
        assertThat(setting.type()).isEqualTo(AiProviderType.valueOf(type.name()));
    }

    @Test
    void thatABlankAddressShouldResultIntoTheDefaultOfTheType() {
        // when / then
        assertThat(converter.toEntity(LifeArea.WORK, new AiSettingDataDto(AiProviderTypeDto.OPENAI, " ", "m")).baseUrl())
                .isNull();
        assertThat(converter.toEntity(LifeArea.WORK, new AiSettingDataDto(AiProviderTypeDto.OPENAI, null, "m")).baseUrl())
                .isNull();
    }

    @Test
    void thatAnAreaWithoutSettingShouldHaveNoData() {
        // when
        var item = converter.toListItem(LifeArea.PERSONAL, null, false);

        // then
        assertThat(item.area()).isEqualTo(LifeAreaDto.PERSONAL);
        assertThat(item.data()).isNull();
        assertThat(item.apiKeySet()).isFalse();
    }

    @Test
    void thatASettingShouldResultIntoItsDataAndTheKeyFlag() {
        // given
        var setting = AiSetting.builder()
                .area(LifeArea.WORK).type(AiProviderType.OLLAMA).baseUrl("http://o").model("llama").build();

        // when
        var item = converter.toListItem(LifeArea.WORK, setting, true);

        // then
        assertThat(item.data()).isEqualTo(new AiSettingDataDto(AiProviderTypeDto.OLLAMA, "http://o", "llama"));
        assertThat(item.apiKeySet()).isTrue();
    }
}
