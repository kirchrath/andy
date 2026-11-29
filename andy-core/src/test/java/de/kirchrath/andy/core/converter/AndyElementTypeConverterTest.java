package de.kirchrath.andy.core.converter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.dto.AndyElementTypeDto;

class AndyElementTypeConverterTest {

    private final AndyElementTypeConverter andyElementTypeConverter =
            new AndyElementTypeConverter(new AndyElementTypeMapperImpl());

    @ParameterizedTest
    @EnumSource(AndyElementTypeDto.class)
    void thatConvertingADtoTypeShouldResultIntoTheEntityTypeWithTheSameName(AndyElementTypeDto type) {
        // given
        var expected = AndyElementType.valueOf(type.name());

        // when
        var converted = andyElementTypeConverter.toEntity(type);

        // then
        assertThat(converted).isEqualTo(expected);
    }

    @Test
    void thatConvertingNullShouldResultIntoNull() {
        // given
        AndyElementTypeDto type = null;

        // when
        var converted = andyElementTypeConverter.toEntity(type);

        // then
        assertThat(converted).isNull();
    }
}
