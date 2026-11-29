package de.kirchrath.luna.core.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import de.kirchrath.luna.core.data.entity.LifeArea;
import de.kirchrath.luna.core.dto.LifeAreaDto;

class LifeAreaConverterTest {

    private final LifeAreaConverter lifeAreaConverter = new LifeAreaConverter(new LifeAreaMapperImpl());

    @ParameterizedTest
    @EnumSource(LifeAreaDto.class)
    void thatConvertingADtoAreaShouldResultIntoTheEntityAreaWithTheSameName(LifeAreaDto area) {
        // given
        var expected = LifeArea.valueOf(area.name());

        // when
        var converted = lifeAreaConverter.toEntity(area);

        // then
        assertThat(converted).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(de.kirchrath.luna.core.dto.mail.LifeAreaDto.class)
    void thatConvertingTheAreaOfAnEmailShouldResultIntoTheEntityAreaWithTheSameName(
            de.kirchrath.luna.core.dto.mail.LifeAreaDto area) {
        // given
        var expected = LifeArea.valueOf(area.name());

        // when
        var converted = lifeAreaConverter.toEntity(area);

        // then
        assertThat(converted).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(de.kirchrath.luna.core.dto.project.LifeAreaDto.class)
    void thatConvertingTheAreaOfAProjectShouldResultIntoTheEntityAreaWithTheSameName(
            de.kirchrath.luna.core.dto.project.LifeAreaDto area) {
        // given
        var expected = LifeArea.valueOf(area.name());

        // when
        var converted = lifeAreaConverter.toEntity(area);

        // then
        assertThat(converted).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(LifeArea.class)
    void thatConvertingAnEntityAreaShouldResultIntoTheDtoAreaWithTheSameName(LifeArea area) {
        // when
        var converted = lifeAreaConverter.toDto(area);

        // then
        assertThat(converted.name()).isEqualTo(area.name());
    }

    @Test
    void thatConvertingNoAreasShouldResultIntoAllAreas() {
        // when
        var areas = lifeAreaConverter.toAreas(List.of());

        // then
        assertThat(areas).containsExactlyInAnyOrder(LifeArea.values());
    }

    @Test
    void thatConvertingSomeAreasShouldResultIntoTheseAreas() {
        // when
        var areas = lifeAreaConverter.toAreas(List.of(LifeAreaDto.WORK, LifeAreaDto.WORK));

        // then
        assertThat(areas).containsExactly(LifeArea.WORK);
    }
}
